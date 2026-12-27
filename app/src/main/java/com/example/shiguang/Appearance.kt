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

private val tones = listOf(0xffa64b38,0xff176e67,0xff73578f,0xff456535)
fun accentColor(look:Look,photo:Bitmap?):Color {
    val base=when {
        !look.auto -> Color(0xff3360a1)
        look.wall==4 && photo!=null -> {
            val swatch=Bitmap.createScaledBitmap(photo,1,1,true)
            val hsv=FloatArray(3)
            android.graphics.Color.colorToHSV(swatch.getPixel(0,0),hsv)
            Color.hsv(hsv[0],.66f,.53f)
        }
        else -> Color(tones.getOrElse(look.wall){tones[0]})
    }
    return if(look.dark) lerp(base,Color.White,.60f) else base
}
@Composable fun Backdrop(look:Look,photo:Bitmap?) {
    val mod=Modifier.fillMaxSize()
    Box(mod.background(MaterialTheme.colorScheme.surface)) {
        Box(mod.graphicsLayer { alpha=1-look.fade/100f }.blur(look.blur.dp)) {
            val matrix=ColorMatrix().apply { val b=look.light/100f;setToScale(b,b,b,1f) }
            when {
                look.wall==4 && photo!=null -> Image(photo.asImageBitmap(),null,mod,contentScale=ContentScale.Crop,colorFilter=ColorFilter.colorMatrix(matrix))
                look.wall in 1..3 -> {
                    val pair=when(look.wall) {
                        1 -> listOf(Color(0xff2f6261),Color(0xffa8cbc1))
                        2 -> listOf(Color(0xff7997c4),Color(0xfff0bdc0))
                        else -> listOf(Color(0xff4c716c),Color(0xffb7ca96))
                    }
                    Box(mod.background(Brush.linearGradient(pair)))
                    val delta=look.light-100
                    Box(mod.background((if(delta>0) Color.White else Color.Black).copy(alpha=kotlin.math.abs(delta)/100f)))
                }
                else -> Image(painterResource(R.drawable.dawn),null,mod,contentScale=ContentScale.Crop,colorFilter=ColorFilter.colorMatrix(matrix))
            }
        }
        Box(mod.background(Brush.verticalGradient(listOf(Color.Black.copy(alpha=if(look.dark).58f else .43f),Color.Black.copy(alpha=if(look.dark).32f else .08f)))))
    }
}
@Composable fun Panel(content:@Composable ColumnScope.()->Unit) {
    Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(22.dp),color=MaterialTheme.colorScheme.surface.copy(alpha=.90f)) {
        Column(Modifier.padding(horizontal=16.dp,vertical=12.dp),verticalArrangement=Arrangement.spacedBy(6.dp),content=content)
    }
}
@Composable fun Heading(title:String,sub:String) {
    Column(Modifier.padding(start=4.dp,top=10.dp,bottom=8.dp)) {
        Text(title,color=Color.White,fontSize=32.sp,fontWeight=FontWeight.Bold)
        Text(sub,color=Color.White,fontSize=14.sp)
    }
}
@Composable fun Label(text:String) { Text(text,fontSize=18.sp,fontWeight=FontWeight.Bold) }
@Composable fun Hint(text:String) { Text(text,fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant) }
@Composable fun Choices(names:List<String>,selected:Int,choose:(Int)->Unit) {
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
        names.forEachIndexed { i,name ->
            val active=i==selected
            Surface(onClick={ choose(i) },modifier=Modifier.weight(1f),shape=RoundedCornerShape(12.dp),
                color=if(active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha=.55f),
                contentColor=if(active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface) {
                Box(Modifier.heightIn(min=43.dp),contentAlignment=Alignment.Center) { Text(name,fontSize=14.sp) }
            }
        }
    }
}
@Composable private fun Option(name:String,v:Boolean,onChange:(Boolean)->Unit) {
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
        Text(name,Modifier.weight(1f))
        Switch(v,onChange)
    }
}
@Composable private fun Adjust(name:String,value:Int,min:Int,max:Int,suffix:String,change:(Int)->Unit) {
    Row(verticalAlignment=Alignment.CenterVertically) {
        Text(name,fontSize=14.sp,modifier=Modifier.width(58.dp))
        Slider(value.toFloat(),{change(it.toInt())},Modifier.weight(1f),valueRange=min.toFloat()..max.toFloat())
        Text("$value$suffix",Modifier.width(54.dp),fontSize=13.sp)
    }
}
@Composable fun Settings(v:Look,photo:Bitmap?,busy:Boolean,change:(Look)->Unit,upload:()->Unit,
                        alerts:Boolean,onAlerts:(Boolean)->Unit,preview:()->Unit) {
    Heading("设置","拾光  /  个性化")
    Spacer(Modifier.height(66.dp))
    Panel {
        Label("壁纸与外观")
        Choices(listOf("晨曦","松绿","云霞","青苔"),v.wall) {change(v.copy(wall=it))}
        Row(verticalAlignment=Alignment.CenterVertically) {
            if(photo!=null) {
                Image(photo.asImageBitmap(),"我的壁纸",Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).clickable {change(v.copy(wall=4))},contentScale=ContentScale.Crop)
                Spacer(Modifier.width(10.dp))
            }
            OutlinedButton(upload,Modifier.weight(1f),enabled=!busy) {Text(if(busy)"正在加载…" else if(v.wall==4)"从相册更换壁纸" else "从相册选择壁纸")}
        }
        Adjust("模糊",v.blur,0,32," dp"){change(v.copy(blur=it))}
        Adjust("亮度",v.light,30,160,"%"){change(v.copy(light=it))}
        Adjust("透明度",v.fade,0,100,"%"){change(v.copy(fade=it))}
        Option("主题色随壁纸变化",v.auto){change(v.copy(auto=it))}
        Option("深色模式",v.dark){change(v.copy(dark=it))}
        TextButton({change(Look())}) { Text("恢复默认外观") }
    }
    Panel {
        Option("应用内提醒",alerts,onAlerts)
        Hint("拾光在前台时，按待办、课程和考试的开始时间提醒。")
        TextButton(preview){Text("预览提醒")}
    }
}
