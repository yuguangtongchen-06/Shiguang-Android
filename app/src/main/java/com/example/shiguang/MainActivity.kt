package com.example.shiguang

import android.graphics.Bitmap
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.time.*
import androidx.compose.ui.graphics.drawscope.withTransform
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.lifecycle.Lifecycle
import kotlinx.coroutines.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        val store = Store(applicationContext)
        setContent { Planner(store, lifecycle) }
    }
}

private val tabs = listOf("今日","月历","校园","统计","设置")
private val symbols = listOf(
    "M3,6 L5,8 L8,4 M12,6 H21 M3,13 L5,15 L8,11 M12,13 H21 M4,20 H20",
    "M5,5 H19 Q21,5 21,7 V19 Q21,21 19,21 H5 Q3,21 3,19 V7 Q3,5 5,5 Z M8,3 V7 M16,3 V7 M3,10 H21 M8,15 H10 M14,15 H16",
    "M2,9 L12,4 L22,9 L12,14 Z M6,12 V17 Q12,21 18,17 V12 M22,9 V16",
    "M4,20 V13 H7 V20 Z M11,20 V4 H14 V20 Z M18,20 V9 H21 V20 Z",
    "M3,6 H8 M13,6 H21 M3,12 H13 M18,12 H21 M3,18 H6 M11,18 H21 M8,4 H12 V8 H8 Z M14,10 H18 V14 H14 Z M7,16 H11 V20 H7 Z"
)
@Composable private fun Symbol(index:Int) {
    val path = remember(index) { androidx.compose.ui.graphics.vector.PathParser().parsePathString(symbols[index]).toPath() }
    val color = LocalContentColor.current
    Canvas(Modifier.size(24.dp)) {
        withTransform({
            scale(size.width/24, size.height/24, androidx.compose.ui.geometry.Offset.Zero)
        }) { drawPath(path,color,style=androidx.compose.ui.graphics.drawscope.Stroke(1.8f,cap=StrokeCap.Round,join=StrokeJoin.Round)) }
    }
}
@Composable fun Planner(store:Store, lifecycle:Lifecycle) {
    var data by remember { mutableStateOf(store.data) }
    var look by remember { mutableStateOf(store.look) }
    var alerts by remember { mutableStateOf(store.alerts) }
    var goal by remember { mutableIntStateOf(store.goal) }
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var loading by remember { mutableStateOf(true) }
    var today by remember { mutableStateOf(LocalDate.now()) }
    var day by rememberSaveable { mutableStateOf(today) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var section by rememberSaveable { mutableIntStateOf(0) }
    var editor by rememberSaveable { mutableStateOf<Entry?>(null) }
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    fun style(v:Look) { look=v; store.look=v }
    fun message(text:String) { scope.launch { snack.currentSnackbarData?.dismiss(); snack.showSnackbar(text) } }
    fun commit(next:List<Entry>, text:String) {
        val before = data
        data=next; store.data=next
        scope.launch {
            snack.currentSnackbarData?.dismiss()
            if (snack.showSnackbar(text,"撤销",duration=SnackbarDuration.Short)==SnackbarResult.ActionPerformed && data===next) {
                data=before; store.data=before
            }
        }
    }
    LaunchedEffect(Unit) {
        photo=store.loadPhoto()
        if (look.wall==4 && photo==null) style(look.copy(wall=0))
        loading=false
    }
    val picker=rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if(uri!=null) scope.launch {
            loading=true
            try { photo=store.importPhoto(uri); style(look.copy(wall=4)); message("已更换壁纸") }
            catch(e:Exception) { if(e is CancellationException) throw e; message("图片无法读取，请重新选择") }
            finally { loading=false }
        }
    }
    LaunchedEffect(Unit) {
        var last = ""
        while(true) {
            val now=LocalDateTime.now()
            if (today!=now.toLocalDate()) {
                if(day==today) day=now.toLocalDate()
                today=now.toLocalDate()
            }
            val minute=now.toLocalTime().withSecond(0).withNano(0).toString()
            if(alerts && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) && last!=today.toString()+minute) {
                val due=data.filter { it.occurs(today) && !it.done && it.time==minute }
                if(due.isNotEmpty()) { last=today.toString()+minute; message("拾光提醒 · "+due.joinToString { it.title }) }
            }
            delay(5000)
        }
    }
    val accent=remember(look.wall,look.auto,look.dark,photo) { accentColor(look,photo) }
    val colors=if(look.dark) darkColorScheme(primary=accent,onPrimary=Color(0xff192023),surface=Color(0xff1b2229))
               else lightColorScheme(primary=accent,onPrimary=Color.White,surface=Color(0xfffffcfa))
    MaterialTheme(colorScheme=colors) {
        val updates=rememberUpdatePanel(store,::message)
        BackHandler(tab!=0 && editor==null) { tab=0;day=today }
        Box(Modifier.fillMaxSize()) {
            Backdrop(look,photo)
            Scaffold(containerColor=Color.Transparent, snackbarHost={SnackbarHost(snack)},
                bottomBar={
                    NavigationBar(containerColor=colors.surface.copy(alpha=.95f)) {
                        tabs.forEachIndexed { i,t ->
                            NavigationBarItem(tab==i,{tab=i;if(i==0)day=today},
                                icon={Symbol(i)},label={Text(t)},colors=NavigationBarItemDefaults.colors(
                                    selectedIconColor=accent, selectedTextColor=accent,indicatorColor=accent.copy(alpha=.15f)))
                        }
                    }
                },
                floatingActionButton={
                    if(tab<=2) {
                        val type=if(tab==2) Kind.entries[section+1] else Kind.TODO
                        ExtendedFloatingActionButton(onClick={editor=Entry(type,day)},containerColor=accent,contentColor=colors.onPrimary) {
                            Text("＋  "+type.label,fontWeight=FontWeight.Bold)
                        }
                    }
                }
            ) { padding ->
                key(tab) {
                    Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())
                        .padding(horizontal=18.dp,vertical=16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                        val edit:(Entry)->Unit={editor=it}
                        val toggle:(Entry)->Unit={commit(data.toggle(it),if(it.done)"已恢复" else "已完成")}
                        when(tab) {
                            0,1 -> Agenda(tab==1,day,today,data,{day=it},edit,toggle)
                            2 -> Campus(section,{section=it},day,today,{day=it},data,edit,toggle,goal,{goal=it;store.goal=it})
                            3 -> Report(today,data.filter { it.kind==Kind.TODO })
                            else -> {
                                Settings(look,photo,loading,::style,{
                                picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
                            },alerts,{alerts=it;store.alerts=it},{message(if(alerts)"拾光提醒 · 记得查看今日日程" else "请先开启提醒")})
                            }
                        }
                        if (tab==4) {
                            BackupPanel(store,loading,::message) {
                                snack.currentSnackbarData?.dismiss()
                                data=store.data
                                look=store.look
                                goal=store.goal
                                alerts=store.alerts
                                photo=store.loadPhoto()
                            }
                            updates()
                        }
                        Spacer(Modifier.height(if(tab<=2) 85.dp else 12.dp))
                    }
                }
            }
            editor?.let { item ->
                val exists=data.any { it.id==item.id }
                EditDialog(item,exists,data,{editor=null},{
                    editor=null
                    commit(data.filterNot { it.id==item.id },"已删除"+item.kind.label)
                }) { saved ->
                    editor=null
                    if(saved.kind!=Kind.CREDIT) day=saved.day
                    commit(if(exists) data.map { if(it.id==saved.id)saved else it } else data+saved,"已保存"+saved.kind.label)
                }
            }
        }
    }
}



