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
import androidx.compose.ui.text.style.TextDecoration
import java.time.temporal.ChronoUnit

@Composable private fun Calendar(month:Boolean,day:LocalDate,today:LocalDate,items:List<Entry>,select:(LocalDate)->Unit) {
    val start=if(month)day.withDayOfMonth(1) else day.monday()
    val offset=start.dayOfWeek.value-1
    val n=if(month)day.lengthOfMonth() else 7
    Panel {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text("${day.year} 年 ${day.monthValue} 月",Modifier.weight(1f),fontWeight=FontWeight.Bold)
            TextButton({select(today)}) {Text("今天")}
            for(i in listOf(-1L,1L)) IconButton({ select(if(month) day.plusMonths(i) else day.plusWeeks(i)) }) {
                Text(if(i<0)"‹" else "›",fontSize=26.sp)
            }
        }
        Row { for(s in weekdays) Box(Modifier.weight(1f),contentAlignment=Alignment.Center){Hint(s.toString())} }
        repeat((offset+n+6)/7) { r ->
            Row {
                repeat(7) { c ->
                    val index=r*7+c-offset
                    val date=start.plusDays(index.toLong())
                    val color=MaterialTheme.colorScheme.primary
                    val chosen=day==date
                    val ink=if(chosen)MaterialTheme.colorScheme.onPrimary else if(date==today)color else LocalContentColor.current
                    if(index !in 0 until n) Spacer(Modifier.weight(1f))
                    else Column(Modifier.weight(1f).clip(RoundedCornerShape(13.dp))
                        .background(if(chosen)color else if(date==today)color.copy(alpha=.12f) else Color.Transparent)
                        .clickable{select(date)}.padding(vertical=7.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                        Text(date.dayOfMonth.toString(),color=ink,fontWeight=FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Box(Modifier.size(4.dp).background(if(items.any { it.occurs(date) })ink else Color.Transparent,CircleShape))
                    }
                }
            }
        }
    }
}

@Composable private fun Event(e:Entry,edit:(Entry)->Unit,extra:String="") {
    val accent=if(e.kind==Kind.EXAM) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Row(Modifier.fillMaxWidth().clickable{edit(e)}.padding(vertical=8.dp),verticalAlignment=Alignment.CenterVertically) {
        Column(Modifier.width(62.dp)) {
            Text(e.time,fontWeight=FontWeight.Bold,color=accent)
            Hint(e.end)
        }
        Spacer(Modifier.width(3.dp).height(40.dp).background(accent,CircleShape))
        Column(Modifier.weight(1f).padding(start=12.dp)) {
            Text(e.title,fontWeight=FontWeight.SemiBold)
            Hint(listOf(e.kind.label,e.place,extra).filter(String::isNotBlank).joinToString(" · "))
        }
    }
}

@Composable fun Agenda(month:Boolean,day:LocalDate,today:LocalDate,data:List<Entry>,select:(LocalDate)->Unit,
                       edit:(Entry)->Unit,toggle:(Entry)->Unit) {
    val current=data.filter { it.occurs(day) }
    val tasks=current.filter {it.kind==Kind.TODO}
    val events=current.filter {it.kind in timed}.sortedBy {it.time}
    val done=tasks.filter {it.done}
    var sort by rememberSaveable {mutableIntStateOf(0)}
    var folded by rememberSaveable(day) {mutableStateOf(true)}
    val todo=tasks.filterNot {it.done}.let { when(sort) {
        0 -> it.sortedBy { t->t.time.ifEmpty {"99"} }
        1 -> it.sortedByDescending { t->t.priority }
        else -> it
    } }
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
        Heading(if(month)"月历" else if(day==today)"今日" else day.short(),day.short()+"  星期"+weekdays[day.dayOfWeek.value-1])
        Box(Modifier.size(72.dp),contentAlignment=Alignment.Center) {
            CircularProgressIndicator(progress={done.size.toFloat()/tasks.size.coerceAtLeast(1)},modifier=Modifier.size(68.dp),
                color=Color(0xffffdbb7),trackColor=Color.White.copy(alpha=.35f),strokeWidth=5.dp)
            Text(tasks.rate(),color=Color.White,fontWeight=FontWeight.Bold)
        }
    }
    Calendar(month,day,today,data,select)
    if(events.isNotEmpty()) Panel { Label("校园日程");events.forEach {Event(it,edit)} }
    Panel {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text("待办事项  ${todo.size}",Modifier.weight(1f),fontWeight=FontWeight.Bold,fontSize=18.sp)
            TextButton({sort=(sort+1)%3}){Text(listOf("按时间","按优先级","默认排序")[sort]+"  ↕")}
        }
        if(todo.isEmpty()) Hint(if(done.isEmpty())"暂无待办，点右下角添加第一项。" else "这一天的待办都完成了。")
        todo.forEach { TaskRow(it,edit,toggle) }
        if(done.isNotEmpty()) {
            TextButton({folded=!folded}){Text("已完成  ${done.size}  "+if(folded)"﹀" else "︿")}
            if(!folded) done.forEach { TaskRow(it,edit,toggle) }
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable private fun TaskRow(e:Entry,edit:(Entry)->Unit,toggle:(Entry)->Unit) {
    Row(Modifier.fillMaxWidth().clickable{edit(e)}.padding(vertical=4.dp),verticalAlignment=Alignment.CenterVertically) {
        Checkbox(e.done,{toggle(e)})
        Column(Modifier.weight(1f)){
            Text(e.title,textDecoration=if(e.done)TextDecoration.LineThrough else null)
            Hint(e.time.ifEmpty{"全天"}+if(e.repeat>0)"  ·  "+repeats[e.repeat] else "")
        }
        if(e.priority>0) Text(priorities[e.priority],color=if(e.priority==3)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
    }
}

@Composable fun Campus(section:Int,change:(Int)->Unit,day:LocalDate,today:LocalDate,select:(LocalDate)->Unit,
                       data:List<Entry>,edit:(Entry)->Unit,toggle:(Entry)->Unit,goal:Int,setGoal:(Int)->Unit) {
    Heading("校园","拾光  /  学业计划")
    Panel { Choices(listOf("课程表","考试","学分"),section,change) }
    when(section) {
        0 -> {
            val from=day.monday()
            val courses=data.filter {it.kind==Kind.CLASS}.sortedBy {it.time}
            Panel {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    IconButton({select(day.minusWeeks(1))}){Text("‹",fontSize=26.sp)}
                    Box(Modifier.weight(1f),contentAlignment=Alignment.Center){Text(from.short()+" – "+from.plusDays(6).short(),fontWeight=FontWeight.Bold)}
                    IconButton({select(day.plusWeeks(1))}){Text("›",fontSize=26.sp)}
                }
                TextButton({select(today)}) {Text("回到本周")}
                repeat(7) { i->
                    val date=from.plusDays(i.toLong())
                    val list=courses.filter { it.occurs(date) }
                    HorizontalDivider()
                    Row(Modifier.fillMaxWidth().clickable {select(date)}.padding(vertical=5.dp),verticalAlignment=Alignment.CenterVertically) {
                        Text("周"+weekdays[i]+"  "+date.short(),Modifier.weight(1f),fontWeight=FontWeight.Bold,color=if(date==day)MaterialTheme.colorScheme.primary else LocalContentColor.current)
                        Hint(if(list.isEmpty())"无课" else "${list.size} 节")
                    }
                    list.forEach { e->Event(e,edit,if(e.interval==1)"每周" else "隔周") }
                }
            }
            if(courses.isNotEmpty()) Panel{
                Label("全部课程")
                courses.forEach {e->Event(e,edit,"${e.day} 起 · ${e.weeks} 周")}
            }
        }
        1 -> {
            val exams=data.filter { it.kind==Kind.EXAM }.sortedWith(compareBy({it.day},{it.time}))
            if(exams.isEmpty()) Panel {Label("考试安排");Hint("点击右下角添加考试时间、考场和座位。")}
            val (past,next)=exams.partition {it.day<today || it.day==today && LocalTime.now()>=LocalTime.parse(it.end)}
            (next+past.reversed()).forEach {e->
                val delta=ChronoUnit.DAYS.between(today,e.day)
                Panel {
                    Text(e.day.toString()+"   ·   "+when { e in past->"已结束";delta==0L->"今天";else->"还有 $delta 天" },fontWeight=FontWeight.Bold)
                    Event(e,edit)
                    if(e.note.isNotBlank())Hint(e.note)
                }
            }
        }
        else -> Credits(data.filter { it.kind==Kind.CREDIT },edit,toggle,goal,setGoal)
    }
}
@Composable private fun Credits(list:List<Entry>,edit:(Entry)->Unit,toggle:(Entry)->Unit,goal:Int,setGoal:(Int)->Unit) {
    var setting by remember {mutableStateOf(false)}
    Panel {
        Label("已修 "+list.total(true)+"   ·   在修 "+list.total(false))
        if(goal>0) {
            LinearProgressIndicator(progress={(list.total(true).toFloat()/goal).coerceAtMost(1f)},modifier=Modifier.fillMaxWidth())
            Hint("目标 $goal 学分    还需 "+(goal.toBigDecimal()-list.total(true).toBigDecimal()).max(java.math.BigDecimal.ZERO).stripTrailingZeros().toPlainString()+" 学分")
        }
        TextButton({setting=true}){ Text("设置学分目标") }
        Hint("手动录入每门课的学分，勾选后计入已修。")
    }
    list.groupBy { it.term.ifBlank {"未分类"} }.forEach { (term,items)->
        Panel {
            Label(term)
            items.forEach { e->
                Row(Modifier.fillMaxWidth().clickable{edit(e)},verticalAlignment=Alignment.CenterVertically) {
                    Checkbox(e.done,{toggle(e)})
                    Text(e.title,Modifier.weight(1f))
                    Text(e.credits.pretty()+" 学分")
                }
            }
        }
    }
    if(setting) {
        var target by remember {mutableStateOf(if(goal>0)goal.toString() else "")}
        AlertDialog(onDismissRequest={setting=false},title={Text("学分目标")},text={
            OutlinedTextField(target,{target=it.filter(Char::isDigit).take(4)},label={Text("目标学分（整数）")},singleLine=true)
        },confirmButton={TextButton({setGoal(target.toInt());setting=false},enabled=(target.toIntOrNull()?:0)>0){Text("保存")}},
            dismissButton={TextButton({setting=false}){Text("取消")}})
    }
}
