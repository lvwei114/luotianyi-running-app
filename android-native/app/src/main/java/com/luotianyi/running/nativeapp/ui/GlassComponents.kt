package com.luotianyi.running.nativeapp.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

@Composable fun GlassPanel(modifier:Modifier=Modifier,spacing:Dp=12.dp,content:@Composable ColumnScope.()->Unit) {
    // A translucent surface must not reveal the hardware shadow beneath its own fill.
    Surface(modifier.fillMaxWidth(),shape=RoundedCornerShape(23.dp),color=AppSurface,
        border=BorderStroke(1.dp,Color.White.copy(alpha=.75f)),shadowElevation=0.dp,tonalElevation=0.dp) {
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(spacing),content=content)
    }
}
@Composable fun SettingLink(title:String,icon:ImageVector,value:String="",action:()->Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick=action).padding(vertical=10.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        Icon(icon,null,Modifier.size(20.dp),tint=RunOrange)
        Text(title,Modifier.weight(1f),fontSize=13.sp)
        if(value.isNotBlank())Text(value,fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        Icon(Icons.Outlined.ChevronRight,null,Modifier.size(17.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
@Composable fun SettingGroup(title:String,content:@Composable ColumnScope.()->Unit) {
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text(title,fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(start=4.dp))
        Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(23.dp),color=AppSurface,border=BorderStroke(1.dp,Color.White.copy(alpha=.75f))) {
            Column(Modifier.padding(horizontal=14.dp,vertical=6.dp),content=content)
        }
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun CompactVolume(label:String,value:Int,change:(Int)->Unit) {
    var local by remember(value) {mutableFloatStateOf(value.toFloat())}
    Row(Modifier.fillMaxWidth().heightIn(min=42.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        Text(label,Modifier.width(56.dp),fontSize=12.sp)
        Slider(value=local,onValueChange={local=it},modifier=Modifier.weight(1f),onValueChangeFinished={change(local.roundToInt())},valueRange=0f..100f,
            thumb={Box(Modifier.size(13.dp).background(LuoBlue,CircleShape).border(2.dp,Color.White,CircleShape))},
            track={sliderState->SliderDefaults.Track(sliderState,Modifier.height(3.dp),thumbTrackGapSize=0.dp,drawStopIndicator=null)})
        Text(local.roundToInt().toString(),Modifier.width(25.dp),fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
@Composable fun DataCell(value:String,label:String,modifier:Modifier=Modifier) {
    Surface(modifier,shape=RoundedCornerShape(17.dp),color=Color.White.copy(alpha=.5f),border=BorderStroke(1.dp,Color.White.copy(alpha=.8f))) {
        Column(Modifier.padding(horizontal=6.dp,vertical=12.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(6.dp)) {
            Text(value,fontSize=19.sp,fontWeight=FontWeight.SemiBold,maxLines=1)
            Text(label,fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
