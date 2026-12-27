package com.example.shiguang

import androidx.test.platform.app.InstrumentationRegistry
import android.content.ContextWrapper
import android.graphics.Bitmap
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate
import java.util.UUID
import org.json.*
import org.junit.Assert.*
import org.junit.Test

class MaintenanceTest {
    @Test fun backupRoundTripAndRejectBadData() {
        val base=InstrumentationRegistry.getInstrumentation().targetContext
        val name="test-"+UUID.randomUUID()
        val isolated=object: ContextWrapper(base) {
            override fun getSharedPreferences(key:String,mode:Int)=base.getSharedPreferences(name,mode)
            override fun getNoBackupFilesDir()=File(base.cacheDir,name).apply { mkdirs() }
        }
        try {
            val db=Store(isolated)
            val rows=Kind.entries.map { Entry(it,LocalDate.of(2026,12,25),"校内日程",
                time="11:00",end="12:30",credits=3.5,interval=2,note="备份测试",term="秋") }
            db.data=rows
            db.goal=150
            db.alerts=false
            db.look=Look(wall=4,blur=12,dark=true)
            db.wallFile.baseFile.outputStream().use { Bitmap.createBitmap(20,20,Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG,90,it) }
            val out=ByteArrayOutputStream()
            db.exportTo(out)
            db.data=emptyList()
            db.goal=0
            db.alerts=true
            db.look=Look()
            db.restore(db.parseBackup(out.toByteArray().inputStream()))
            assertEquals(rows,db.data)
            assertEquals(150,db.goal)
            assertFalse(db.alerts)
            assertEquals(Look(wall=4,blur=12,dark=true),db.look)
            assertTrue(db.wallFile.baseFile.length()>0)
            assertTrue(runCatching { db.parseBackup("invalid".byteInputStream()) }.isFailure)
            assertEquals(rows,db.data)
        } finally {
            base.deleteSharedPreferences(name)
            File(base.cacheDir,name).deleteRecursively()
        }
    }
    @Test fun releaseRules() {
        val asset=JSONObject().put("name","Shiguang-1.10.0.apk")
            .put("size",123L).put("digest","sha256:"+"a".repeat(64))
            .put("browser_download_url","$RELEASES/download/v1.10.0/Shiguang-1.10.0.apk")
        val json=JSONObject().put("tag_name","v1.10.0").put("prerelease",false)
            .put("draft",false).put("assets",JSONArray().put(asset))
        assertTrue(newer(parseRelease(json).version,"1.9.0"))
        assertFalse(newer("1.1.0","1.1.0"))
        asset.put("browser_download_url","https://example.org/other.apk")
        assertTrue(runCatching{parseRelease(json)}.isFailure)
    }
}
