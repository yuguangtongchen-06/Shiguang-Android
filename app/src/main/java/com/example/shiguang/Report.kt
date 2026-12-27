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

@Composable fun Report(today:LocalDate,tasks:List<Entry>) {
    var month by rememberSaveable {mutableStateOf(false)}
    var date by rememberSaveable {mutableStateOf(today)}
    val start=if(month)date.withDayOfMonth(1) else date.monday()
    val n=if(month)date.lengthOfMonth() else 7
    val range=tasks.filter { it.day>=start && it.day<start.plusDays(n.toLong()) }
    val bars=List(n){i->range.count {it.day==start.plusDays(i.toLong())&&it.done}}
    val max=bars.maxOrNull()?.coerceAtLeast(1)?:1
    Heading("统计","拾光  /  待办回顾")
    Panel {
        Choices(listOf("周","月"),if(month)1 else 0){month=it==1;date=today}
        Row(verticalAlignment=Alignment.CenterVertically) {
            IconButton({date=if(month)date.minusMonths(1) else date.minusWeeks(1)}){Text("‹",fontSize=26.sp)}
            Box(Modifier.weight(1f),contentAlignment=Alignment.Center) {
                Text(if(month)"${date.year} 年 ${date.monthValue} 月" else start.short()+" – "+start.plusDays(6).short(),fontWeight=FontWeight.Bold)
            }
            IconButton({date=if(month)date.plusMonths(1) else date.plusWeeks(1)}){Text("›",fontSize=26.sp)}
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
            listOf("完成率" to range.rate(),"已完成" to bars.sum().toString(),"任务总数" to range.size.toString()).forEach { (label,value)->
                Column(horizontalAlignment=Alignment.CenterHorizontally) {Label(value);Hint(label)}
            }
        }
    }
    Panel {
        Label("每日完成数量")
        if(range.isEmpty()) Hint("这段时间还没有待办。")
        else Row(Modifier.height(180.dp).fillMaxWidth().horizontalScroll(rememberScrollState()),verticalAlignment=Alignment.Bottom) {
            bars.forEachIndexed {i,num->
                Column(Modifier.width(if(month)30.dp else 40.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                    if(num>0)Hint(num.toString())
                    Box(Modifier.width(15.dp).height((2+110*num/max).dp).background(MaterialTheme.colorScheme.primary,RoundedCornerShape(7.dp)))
                    Hint(if(month)(i+1).toString() else weekdays[i].toString())
                }
            }
        }
        TextButton({date=today}){Text(if(month)"回到本月" else "回到本周")}
    }
}
