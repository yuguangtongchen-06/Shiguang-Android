package com.example.shiguang

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.AtomicFile
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class Look(val wall: Int = 0, val blur: Int = 0, val light: Int = 100, val fade: Int = 0,
                val dark: Boolean = false, val auto: Boolean = true)

class Store(private val context: Context) {
    internal val prefs = context.getSharedPreferences("planner", Context.MODE_PRIVATE)
    internal val wallFile get() = AtomicFile(File(context.noBackupFilesDir, prefs.getString("photoName","wall.jpg")!!))
    var look: Look
        get() = Look(prefs.getInt("wall",0),prefs.getInt("blur",0),prefs.getInt("light",100),
            prefs.getInt("fade",0),prefs.getBoolean("dark",false),prefs.getBoolean("auto",true))
        set(v) { prefs.edit().putInt("wall",v.wall).putInt("blur",v.blur).putInt("light",v.light)
            .putInt("fade",v.fade).putBoolean("dark",v.dark).putBoolean("auto",v.auto).apply() }
    var alerts: Boolean
        get() = prefs.getBoolean("alerts",true)
        set(v) { prefs.edit().putBoolean("alerts",v).apply() }
    var goal: Int
        get() = prefs.getInt("goal",0)
        set(v) { prefs.edit().putInt("goal",v).apply() }
    var data: List<Entry>
        get() = decodeEntries(JSONArray(prefs.getString("items","[]") ?: "[]"))
        set(items) { prefs.edit().putString("items",encodeEntries(items).toString()).apply() }
    internal fun decodeEntries(array: JSONArray): List<Entry> {
            return List(array.length()) { i -> with(array.getJSONObject(i)) {
                Entry(Kind.valueOf(getString("kind")),LocalDate.parse(getString("day")),
                    getString("title"), getString("id"), optString("time"),optString("end"),
                    optString("place"),optString("note"),optBoolean("done"),optInt("priority"),
                    optInt("repeat"),optString("parent"),optInt("weeks",16),optInt("interval",1),
                    optDouble("credits",0.0),optString("term"))
            } }
        }
    internal fun encodeEntries(items: List<Entry>): JSONArray {
            val array = JSONArray()
            for (e in items) array.put(JSONObject().put("kind",e.kind.name).put("day",e.day.toString())
                .put("title",e.title).put("id",e.id).put("time",e.time).put("end",e.end)
                .put("place",e.place).put("note",e.note).put("done",e.done).put("priority",e.priority)
                .put("repeat",e.repeat).put("parent",e.parent).put("weeks",e.weeks)
                .put("interval",e.interval).put("credits",e.credits).put("term",e.term))
            return array
        }
    suspend fun loadPhoto() = withContext(Dispatchers.IO) {
        runCatching { wallFile.openRead().use { BitmapFactory.decodeStream(it) } }.getOrNull()
    }
    suspend fun importPhoto(uri: Uri): Bitmap = withContext(Dispatchers.IO) {
        val source = ImageDecoder.createSource(context.contentResolver,uri)
        val photo = ImageDecoder.decodeBitmap(source) { decoder,info,_ ->
            val w = info.size.width
            val h = info.size.height
            val scale = maxOf(w,h) / 2048.0
            if (scale > 1) decoder.setTargetSize((w/scale).toInt().coerceAtLeast(1),(h/scale).toInt().coerceAtLeast(1))
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
        val wallFile = this@Store.wallFile
        val out = wallFile.startWrite()
        try {
            check(photo.compress(Bitmap.CompressFormat.JPEG,92,out))
            wallFile.finishWrite(out)
        } catch (e:Exception) { wallFile.failWrite(out); throw e }
        photo
    }
}

