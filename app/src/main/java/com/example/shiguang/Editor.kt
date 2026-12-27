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
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.window.Dialog

@Composable private fun Field(name:String,value:String,numeric:Boolean=false,change:(String)->Unit) {
    OutlinedTextField(value,{change(it.take(if(name=="备注") 600 else 90))},Modifier.fillMaxWidth(),
        label={Text(name)},singleLine=name!="备注",maxLines=if(name=="备注")4 else 1,
        keyboardOptions=KeyboardOptions(keyboardType=if(numeric)KeyboardType.Decimal else KeyboardType.Text))
}
@Composable private fun TimeField(name:String,time:String,change:(String)->Unit) {
    val context=LocalContext.current
    TextButton({
        val t=LocalTime.parse(time.ifEmpty { "09:00" })
        TimePickerDialog(context,{_,h,m->change(LocalTime.of(h,m).toString())},t.hour,t.minute,true).show()
    }) { Text(name+"  "+time.ifEmpty { "选择" }) }
}
@Composable fun EditDialog(item:Entry,existing:Boolean,data:List<Entry>,cancel:()->Unit,delete:()->Unit,save:(Entry)->Unit) {
    val context=LocalContext.current
    val kind=item.kind
    var v by rememberSaveable { mutableStateOf(if(!existing && kind in timed)item.copy(time="08:00",end="09:40") else item) }
    var weeks by rememberSaveable {mutableStateOf(item.weeks.toString())}
    var credit by rememberSaveable {mutableStateOf(if(existing)item.credits.pretty() else "")}
    var deleting by rememberSaveable {mutableStateOf(false)}
    var error by rememberSaveable {mutableStateOf("")}
    val conflicts=if(kind in timed)data.filter { v.conflict(it) } else emptyList()
    Dialog(cancel) {
        Surface(shape=RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                Label((if(existing)"编辑" else "新增")+kind.label)
                Column(Modifier.weight(1f,fill=false).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Field(when(kind){Kind.TODO->"待办事项";Kind.EXAM->"考试科目";else->"课程名称"},v.title){v=v.copy(title=it)}
                    if(kind!=Kind.CREDIT){
                        OutlinedButton({
                            val d=v.day
                            DatePickerDialog(context,{_,y,m,day->v=v.copy(day=LocalDate.of(y,m+1,day))},d.year,d.monthValue-1,d.dayOfMonth).show()
                        },Modifier.fillMaxWidth()){ Text((if(kind==Kind.CLASS)"首次上课" else "日期")+"   "+v.day+"  周"+weekdays[v.day.dayOfWeek.value-1]) }
                    }
                    when(kind) {
                        Kind.TODO -> {
                            Row(verticalAlignment=Alignment.CenterVertically) {
                                TimeField("提醒",v.time){v=v.copy(time=it)}
                                if(v.time!="") TextButton({v=v.copy(time="")}){Text("清除")}
                            }
                            Hint("重复")
                            Choices(repeats,v.repeat){v=v.copy(repeat=it)}
                            Hint("优先级")
                            Choices(priorities,v.priority){v=v.copy(priority=it)}
                        }
                        Kind.CLASS,Kind.EXAM -> {
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                                TimeField("开始",v.time){v=v.copy(time=it)}
                                TimeField("结束",v.end){v=v.copy(end=it)}
                            }
                            Field(if(kind==Kind.CLASS)"上课地点" else "考场 / 座位",v.place){v=v.copy(place=it)}
                            if(kind==Kind.CLASS){
                                Choices(listOf("每周","隔周"),v.interval-1){v=v.copy(interval=it+1)}
                                Field("持续周数（含首周）",weeks,true){
                                    weeks=it.filter(Char::isDigit).take(2); v=v.copy(weeks=weeks.toIntOrNull()?:0)
                                }
                                if(v.weeks>0) Hint("最后一次上课  "+v.day.plusWeeks(((v.weeks-1)/v.interval*v.interval).toLong()))
                            }
                            if(conflicts.isNotEmpty()) Text("时间冲突 · "+conflicts.joinToString {it.title},color=MaterialTheme.colorScheme.error)
                        }
                        Kind.CREDIT -> {
                            Field("学分",credit,true) {
                                if(it.matches(Regex("[0-9]{0,3}([.][0-9]{0,2})?"))) {
                                    credit=it;v=v.copy(credits=it.toDoubleOrNull()?:0.0)
                                }
                            }
                            Field("学期 / 分类",v.term){v=v.copy(term=it)}
                            Choices(listOf("在修","已修"),if(v.done)1 else 0){v=v.copy(done=it==1)}
                        }
                    }
                    Field("备注",v.note){v=v.copy(note=it)}
                    if(existing) TextButton({deleting=true}){Text("删除"+kind.label,color=MaterialTheme.colorScheme.error)}
                }
                if(error!="") Text(error,color=MaterialTheme.colorScheme.error)
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End) {
                    TextButton(cancel){Text("取消")}
                    Button({
                        error=v.validation().orEmpty()
                        if(error=="") save(v.copy(title=v.title.trim(),place=v.place.trim()))
                    }){Text(if(conflicts.isEmpty())"保存" else "仍然保存")}
                }
            }
        }
    }
    if(deleting) AlertDialog(onDismissRequest={deleting=false},title={Text("删除"+kind.label+"？")},
        text={Text(if(kind==Kind.CLASS)"此操作会移除这条课程的全部周次。" else v.title)},
        dismissButton={TextButton({deleting=false}){Text("取消")}},confirmButton={TextButton(delete){Text("确认删除")}})
}

