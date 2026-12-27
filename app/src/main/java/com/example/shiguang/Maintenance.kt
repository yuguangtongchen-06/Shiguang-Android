package com.example.shiguang

import android.content.Intent
import android.net.Uri
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import java.io.File
import java.time.LocalDate

@Composable
internal fun BackupPanel(store:Store,loading:Boolean,notify:(String)->Unit,reload:suspend ()->Unit) {
    val resolver=LocalContext.current.contentResolver
    val scope=rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<Snapshot?>(null) }
    fun work(block:suspend ()->Unit) {
        if (busy) return
        busy=true
        scope.launch {
            try { block() }
            catch(e:CancellationException){throw e}
            catch(_:Exception){notify("操作未完成，请检查文件格式、权限与剩余空间")}
            finally { busy=false }
        }
    }
    val save=rememberLauncherForActivityResult(CreateDocument("application/zip")) { uri->
        if(uri!=null) work {
            withContext(Dispatchers.IO){requireNotNull(resolver.openOutputStream(uri,"wt")).use {store.exportTo(it)}}
            notify("已导出拾光备份")
        }
    }
    val load=rememberLauncherForActivityResult(OpenDocument()) { uri->
        if(uri!=null) work {
            pending=withContext(Dispatchers.IO){requireNotNull(resolver.openInputStream(uri)).use {store.parseBackup(it)}}
        }
    }
    Panel {
        Label("数据备份")
        Hint("包含待办、校园记录、设置和自选壁纸。ZIP 文件未加密，请保存在私人位置。")
        Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            Button({save.launch("Shiguang-${LocalDate.now()}.zip")},enabled=!loading&&!busy){Text("导出备份")}
            OutlinedButton({load.launch(arrayOf("*/*"))},enabled=!loading&&!busy){Text("恢复备份")}
        }
    }
    if(busy) AlertDialog(onDismissRequest={},confirmButton={},text={Text("正在处理备份…")})
    pending?.let { s ->
        AlertDialog(onDismissRequest={pending=null},title={Text("用备份替换当前数据？")},text={
            Column {
                Kind.entries.forEach {k->Text(k.label+"  "+s.records.count { it.kind==k }+" 条")}
                Text(if(s.photo==null)"不含相册壁纸" else "含相册壁纸")
                Spacer(Modifier.height(12.dp))
                Text("当前记录、壁纸和外观设置将被覆盖。建议先导出当前数据。")
            }
        },dismissButton={TextButton({pending=null}){Text("取消")}},confirmButton={
            Button({pending=null;work {
                withContext(Dispatchers.IO){store.restore(s)}
                reload()
                notify("备份已恢复")
            }}){Text("确认覆盖")}
        })
    }
}

// The update dialog lives above navigation, so switching tabs doesn't cancel a download.
@Composable internal fun rememberUpdatePanel(store:Store,notify:(String)->Unit): @Composable ()->Unit {
    val ctx=LocalContext.current
    val scope=rememberCoroutineScope()
    val prefs=store.prefs
    var auto by remember {mutableStateOf(prefs.getBoolean("updates",true))}
    var checking by remember {mutableStateOf(false)}
    var release by remember {mutableStateOf<ReleaseInfo?>(null)}
    var percent by remember {mutableIntStateOf(-1)}
    var download by remember {mutableStateOf<Job?>(null)}
    var ready by remember {mutableStateOf<File?>(null)}
    var problem by remember {mutableStateOf("")}
    fun checkNow(manual:Boolean) {
        if(checking || BuildConfig.DEBUG) return
        checking=true
        scope.launch {
            try {
                val r=latestRelease()
                prefs.edit().putLong("lastUpdateCheck",System.currentTimeMillis()).apply()
                if(newer(r.version,BuildConfig.VERSION_NAME) && (manual||auto)) {
                    ready=null;problem="";release=r
                } else if(manual) notify("已是最新版本")
            }catch(e:CancellationException){throw e}
            catch(_:Exception){if(manual)notify("无法读取 GitHub 发布信息，请稍后重试")}
            finally {checking=false}
        }
    }
    LaunchedEffect(Unit) {
        if(auto && System.currentTimeMillis()-prefs.getLong("lastUpdateCheck",0)>86400000L) checkNow(false)
    }
    release?.let { r ->
        fun dismiss(){download?.cancel();release=null}
        AlertDialog(onDismissRequest={dismiss()},title={Text("发现新版本  ${r.version}")},text={
            Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text(r.notes.ifBlank {"功能与体验更新"})
                Hint("GitHub Releases   ·   %.1f MB".format(r.size/1000000.0))
                if(percent>=0) {
                    LinearProgressIndicator(progress={percent/100f},modifier=Modifier.fillMaxWidth())
                    Text(if(percent==100)"校验安装包…" else "已下载 $percent%")
                }
                if(ready!=null) Text("安装包已验证。请在系统安装界面确认更新。")
                if(problem.isNotEmpty()) Text(problem,color=MaterialTheme.colorScheme.error)
            }
        },dismissButton={TextButton({dismiss()}){Text(if(percent>=0)"取消下载" else "稍后")}},
        confirmButton={
            if(ready!=null) Button({
                try {
                    if(ctx.packageManager.canRequestPackageInstalls()) openInstaller(ctx,requireNotNull(ready))
                    else {
                        problem="如需安装，请在系统设置中允许拾光安装此来源的应用，返回后再点安装。"
                        ctx.startActivity(Intent(AndroidSettings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+ctx.packageName)))
                    }
                } catch(_:Exception){problem="无法打开安装程序，请通过发布页下载。"}
            }){Text("安装更新")}
            else if(percent<0) Button({
                problem=""; percent=0
                download=scope.launch {
                    try {ready=fetchUpdate(ctx,r){percent=it}}
                    catch(e:CancellationException){throw e}
                    catch(_:Exception){problem="下载或验证失败，未安装。请检查网络与空间后重试。"}
                    finally {percent=-1}
                }
            }) {Text("下载更新")}
        })
    }
    return {
        Panel {
            Label("拾光  "+BuildConfig.VERSION_NAME)
            if(BuildConfig.DEBUG) Hint("迁移版仅用于导出旧数据。请在正式版恢复备份。")
            else {
                Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                    Text("启动时检查更新",Modifier.weight(1f))
                    Switch(auto,{auto=it;prefs.edit().putBoolean("updates",it).apply()})
                }
                Hint("每天最多自动查询一次 GitHub，不上传个人记录。")
                Row {
                    TextButton({checkNow(true)},enabled=!checking){Text(if(checking)"检查中…" else "检查更新")}
                    TextButton({
                        try {ctx.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(RELEASES)))}
                        catch(_:Exception){notify("未找到可用浏览器")}
                    }){Text("更新日志")}
                }
            }
        }
    }
}
