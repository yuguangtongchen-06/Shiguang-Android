package com.example.shiguang

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.FileProvider
import java.io.File
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.*
import org.json.JSONObject

const val REPO="yuguangtongchen-06/Shiguang-Android"
const val RELEASES="https://github.com/$REPO/releases"
private const val LIMIT=150L*1024*1024
internal data class ReleaseInfo(val version:String,val notes:String,val url:String,val size:Long,val digest:String)
fun versionParts(version:String):List<Int> {
    require(version.matches(Regex("""(0|[1-9][0-9]{0,5})\.(0|[1-9][0-9]{0,5})\.(0|[1-9][0-9]{0,5})""")))
    return version.split('.').map(String::toInt)
}
fun newer(candidate:String,current:String):Boolean {
    val a=versionParts(candidate)
    val b=versionParts(current)
    val i=a.indices.firstOrNull { a[it]!=b[it] } ?: return false
    return a[i]>b[i]
}
internal fun parseRelease(json:JSONObject):ReleaseInfo {
    require(!json.getBoolean("draft") && !json.getBoolean("prerelease"))
    val tag=json.getString("tag_name")
    require(tag.startsWith("v"))
    val version=tag.drop(1)
    versionParts(version)
    val assets=json.getJSONArray("assets")
    val name="Shiguang-$version.apk"
    val asset=(0 until assets.length()).map {assets.getJSONObject(it)}.single {it.getString("name")==name}
    val link="$RELEASES/download/$tag/$name"
    require(asset.getString("browser_download_url")==link)
    val sha=asset.optString("digest").removePrefix("sha256:")
    require(sha.matches(Regex("[a-f0-9]{64}")))
    val length=asset.getLong("size")
    require(length in 1..LIMIT)
    return ReleaseInfo(version,json.optString("body").take(1500),link,length,sha)
}

private fun connect(link:String):HttpsURLConnection {
    var url=URL(link)
    repeat(6) {
        require(url.protocol=="https" && url.host in setOf("github.com","api.github.com","release-assets.githubusercontent.com","objects.githubusercontent.com"))
        val c=url.openConnection() as HttpsURLConnection
        c.connectTimeout=15000
        c.readTimeout=25000
        c.instanceFollowRedirects=false
        c.setRequestProperty("User-Agent","Shiguang-Android/"+BuildConfig.VERSION_NAME)
        try {
            when(c.responseCode) {
                200 -> return c
                301,302,303,307,308 -> url=URL(url,c.getHeaderField("Location"))
                else -> error("HTTP "+c.responseCode)
            }
        } catch(e:Exception) { c.disconnect();throw e }
        c.disconnect()
    }
    error("Too many redirects")
}

internal suspend fun latestRelease()=withContext(Dispatchers.IO) {
    val c=connect("https://api.github.com/repos/$REPO/releases/latest")
    try { parseRelease(JSONObject(c.inputStream.use { it.limited(1024*1024) }.toString(Charsets.UTF_8))) }
    finally { c.disconnect() }
}

@Suppress("DEPRECATION")
internal fun verifyUpdate(ctx:Context,apk:File,version:String) {
    val pm=ctx.packageManager
    val flags=PackageManager.GET_SIGNING_CERTIFICATES
    val current=pm.getPackageInfo(ctx.packageName,flags)
    val next=requireNotNull(pm.getPackageArchiveInfo(apk.absolutePath,flags))
    require(next.packageName==ctx.packageName && next.longVersionCode>current.longVersionCode && next.versionName==version)
    val signers=requireNotNull(current.signingInfo).apkContentsSigners.toSet()
    require(signers.isNotEmpty() && signers==requireNotNull(next.signingInfo).apkContentsSigners.toSet())
}
internal suspend fun fetchUpdate(ctx:Context,r:ReleaseInfo,progress:(Int)->Unit):File=withContext(Dispatchers.IO) {
    val dir=File(ctx.cacheDir,"updates").apply { mkdirs() }
    val part=File.createTempFile("apk-",".part",dir)
    val sha=MessageDigest.getInstance("SHA-256")
    val c=connect(r.url)
    try {
        var total=0L
        var last=-1
        c.inputStream.use { input ->
            part.outputStream().use { output ->
                val buf=ByteArray(65536)
                while(true) {
                    ensureActive()
                    val n=input.read(buf)
                    if(n<0) break
                    total+=n
                    require(total<=r.size)
                    output.write(buf,0,n)
                    sha.update(buf,0,n)
                    val pct=(100*total/r.size).toInt()
                    if(pct!=last) { last=pct;withContext(Dispatchers.Main){progress(pct)} }
                }
            }
        }
        require(total==r.size && sha.digest().joinToString(""){"%02x".format(it)}==r.digest)
        val apk=File(dir,"Shiguang-${r.version}.apk")
        check(part.renameTo(apk))
        try { verifyUpdate(ctx,apk,r.version) } catch(e:Exception){apk.delete();throw e}
        apk
    } finally {c.disconnect();part.delete()}
}
internal fun openInstaller(ctx:Context,apk:File) {
    val uri=FileProvider.getUriForFile(ctx,ctx.packageName+".updates",apk)
    ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
}
