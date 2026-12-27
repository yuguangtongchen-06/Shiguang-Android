package com.example.shiguang

import android.graphics.BitmapFactory
import java.io.*
import java.time.LocalTime
import java.util.UUID
import java.util.zip.*
import org.json.JSONObject

internal const val MAX_JSON = 8 * 1024 * 1024
private const val MAX_PHOTO = 12 * 1024 * 1024
internal fun InputStream.limited(limit: Int): ByteArray {
    val buffer = ByteArray(16384)
    val out = ByteArrayOutputStream()
    while (true) {
        val n = read(buffer)
        if (n < 0) return out.toByteArray()
        require(out.size() + n <= limit)
        out.write(buffer, 0, n)
    }
}

internal data class Snapshot(val records:List<Entry>, val look:Look, val goal:Int,
    val alerts:Boolean, val photo:ByteArray?)

internal fun Store.exportTo(output:OutputStream) {
    val v = look
    val root = JSONObject().put("format","shiguang").put("version",1)
        .put("goal",goal).put("alerts",alerts).put("items",encodeEntries(data))
        .put("wall",v.wall).put("blur",v.blur).put("light",v.light)
        .put("fade",v.fade).put("dark",v.dark).put("auto",v.auto)
    val json = root.toString().toByteArray()
    val wall = wallFile
    val photo = if (wall.baseFile.exists()) wall.openRead().use { it.limited(MAX_PHOTO) } else null
    require(json.size<=MAX_JSON && (photo!=null || v.wall!=4))
    ZipOutputStream(output.buffered()).use { zip ->
        fun add(name:String, bytes:ByteArray) {
            zip.putNextEntry(ZipEntry(name))
            zip.write(bytes)
            zip.closeEntry()
        }
        add("planner.json",json)
        if(photo!=null) add("wall.jpg",photo)
    }
}

internal fun Store.parseBackup(input:InputStream): Snapshot {
    var json:ByteArray?=null
    var photo:ByteArray?=null
    ZipInputStream(input.buffered()).use { zip ->
        while(true) {
            val entry=zip.nextEntry ?: break
            when(entry.name) {
                "planner.json" -> {require(json==null); json=zip.limited(MAX_JSON)}
                "wall.jpg" -> {require(photo==null); photo=zip.limited(MAX_PHOTO)}
                else -> error("Unknown entry")
            }
            zip.closeEntry()
        }
    }
    val root=JSONObject(requireNotNull(json).toString(Charsets.UTF_8))
    require(root.getString("format")=="shiguang" && root.getInt("version")==1)
    val a=root.getJSONArray("items")
    require(a.length()<=50000)
    val items=decodeEntries(a)
    val ids=hashSetOf<String>()
    items.forEach { e ->
        require(e.id.isNotBlank() && ids.add(e.id) && e.validation()==null)
        require(e.priority in 0..3 && e.repeat in 0..3 && e.interval in 1..2 && e.weeks in 1..52)
        require(e.day.year in 1..9999 && e.title.length<=90 && e.note.length<=600)
        require(e.place.length<=90 && e.term.length<=90 && e.credits.isFinite())
        listOf(e.time,e.end).filter { it.isNotEmpty() }.forEach { require(it.length==5 && LocalTime.parse(it).toString()==it) }
    }
    val v=Look(root.getInt("wall"),root.getInt("blur"),root.getInt("light"),root.getInt("fade"),
        root.getBoolean("dark"),root.getBoolean("auto"))
    val target=root.getInt("goal")
    require(target in 0..9999 && v.wall in 0..4 && v.blur in 0..32 && v.light in 30..160 && v.fade in 0..100)
    require(v.wall!=4 || photo!=null)
    photo?.let {
        val opts=BitmapFactory.Options().apply { inJustDecodeBounds=true }
        BitmapFactory.decodeByteArray(it,0,it.size,opts)
        require(opts.outMimeType=="image/jpeg" && opts.outWidth in 1..2048 && opts.outHeight in 1..2048)
        requireNotNull(BitmapFactory.decodeByteArray(it,0,it.size)).recycle()
    }
    return Snapshot(items,v,target,root.getBoolean("alerts"),photo)
}

// A new photo is staged first. One preferences commit switches records and photo together.
internal fun Store.restore(s:Snapshot) {
    val old=wallFile
    val next=File(old.baseFile.parentFile,"wall-"+UUID.randomUUID()+".jpg")
    val before=prefs.all
    try {
        s.photo?.let { bytes -> next.outputStream().use { it.write(bytes);it.fd.sync() } }
        val v=s.look
        if (!prefs.edit().putString("items",encodeEntries(s.records).toString())
            .putInt("goal",s.goal).putBoolean("alerts",s.alerts).putInt("wall",v.wall)
            .putInt("blur",v.blur).putInt("light",v.light).putInt("fade",v.fade)
            .putBoolean("dark",v.dark).putBoolean("auto",v.auto).putString("photoName",next.name).commit()) {
            val rollback=prefs.edit().clear()
            before.forEach { (k,value) -> when(value) {
                is String -> rollback.putString(k,value)
                is Int -> rollback.putInt(k,value)
                is Boolean -> rollback.putBoolean(k,value)
                is Long -> rollback.putLong(k,value)
            } }
            rollback.commit()
            error("Write failed")
        }
    } catch (e:Exception) { next.delete();throw e }
    old.delete()
}
