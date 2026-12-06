package com.luotianyi.running.nativeapp.ui
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.luotianyi.running.nativeapp.data.*

@Composable fun MiniPlayer(state:AppUiState,vm:AppViewModel) {
    val song=state.music.queue.getOrNull(state.music.index)
    Panel("随身听") {
        Text(song?.title ?: "还没有音乐",fontWeight=FontWeight.SemiBold)
        if(state.music.error.isNotEmpty())Text(state.music.error,color=MaterialTheme.colorScheme.error)
        if(song!=null) {
            var dragging by remember {mutableStateOf(false)};var progress by remember {mutableFloatStateOf(0f)}
            Slider(value=if(dragging)progress else state.music.position.coerceIn(0,song.durationMillis).toFloat(),onValueChange={dragging=true;progress=it},onValueChangeFinished={vm.seek(progress.toLong());dragging=false},valueRange=0f..song.durationMillis.coerceAtLeast(1).toFloat())
            Text("${duration(state.music.position)} / ${duration(song.durationMillis)}",style=MaterialTheme.typography.bodySmall)
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
            TextButton(onClick=vm::previous,enabled=song!=null) {Text("上一首")}
            Button(onClick=vm::toggleMusic,enabled=song!=null) {Text(if(state.music.playing)"暂停播放" else "播放")}
            TextButton(onClick=vm::next,enabled=song!=null) {Text("下一首")}
        }
    }
}
@Composable fun MusicScreen(state:AppUiState,vm:AppViewModel) {
    var create by rememberSaveable {mutableStateOf(false)};var name by rememberSaveable {mutableStateOf("")}
    LazyColumn(Modifier.fillMaxSize().padding(horizontal=20.dp),verticalArrangement=Arrangement.spacedBy(14.dp),contentPadding=PaddingValues(bottom=20.dp)) {
        item {Header("音乐")}
        item {GlassPanel {Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)) {
            AlbumIcon()
            Column {Text("音乐随身听",fontWeight=FontWeight.SemiBold);Text("先建歌单，再导入音乐",fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}
        }}}
        item {Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {listOf("1 创建歌单","2 导入音乐 / ZIP","3 播放").forEach {Text(it,fontSize=10.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}}}
        item {Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {Text("我的歌单",style=MaterialTheme.typography.titleMedium);TextButton(onClick={create=true}){Text("＋ 新建歌单")}}}
        if(state.playlists.isEmpty())item {Text("先创建歌单，再导入音频或 ZIP 压缩包。",color=MaterialTheme.colorScheme.onSurfaceVariant)}
        items(state.playlists,key={it.id}) {p->GlassPanel(Modifier.clickable {vm.openPlaylist(p)}) {
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                AlbumIcon()
                Column(Modifier.weight(1f)) {Text(p.name,fontWeight=FontWeight.SemiBold);Text("本地音乐 · 点击查看",fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}
                Icon(Icons.Outlined.ChevronRight,null,Modifier.size(18.dp))
            }
        }}
        item {CompactPlayer(state,vm)}
    }
    if(create)FullDialog("新建歌单",{create=false},compact=true) {
        OutlinedTextField(name,{name=it},label={Text("歌单名称")},singleLine=true,modifier=Modifier.fillMaxWidth())
        Button(enabled=name.isNotBlank(),onClick={vm.createPlaylist(name);create=false;name=""},modifier=Modifier.fillMaxWidth()){Text("创建")}
    }
    state.playlistDetail?.let {PlaylistDialog(it,state,vm,vm::closePlaylist)}
}
@Composable private fun PlaylistDialog(detail:PlaylistDetail,state:AppUiState,vm:AppViewModel,close:()->Unit) {
    var confirmDelete by rememberSaveable {mutableStateOf(false)}
    var name by remember(detail.playlist.id) {mutableStateOf(detail.playlist.name)}
    val audioPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()){uris->if(uris.isNotEmpty())vm.importMusic(uris,detail.playlist.name,detail.playlist.id)}
    val zipPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null)vm.importZip(uri,detail.playlist)}
    val importing=state.importProgress.running
    FullDialog(detail.playlist.name,close,canClose=!importing) {
        GlassPanel {Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)) {
            AlbumIcon()
            Column {Text(detail.playlist.name,fontWeight=FontWeight.SemiBold);Text("${detail.songs.size} 首 · ${duration(detail.songs.sumOf {it.durationMillis})}",color=MaterialTheme.colorScheme.onSurfaceVariant)}
        }}
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick={audioPicker.launch(arrayOf("audio/*"))},enabled=!importing,modifier=Modifier.weight(1f)){Text("导入音频")}
            OutlinedButton(onClick={zipPicker.launch(arrayOf("application/zip","application/x-zip-compressed","application/octet-stream"))},enabled=!importing,modifier=Modifier.weight(1f)){Text("导入 ZIP")}
        }
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {listOf("order" to "顺序","shuffle" to "随机","repeat" to "单曲循环").forEach {(key,label)->FilterChip(selected=state.music.mode==key,onClick={vm.musicMode(key)},label={Text(label)})}}
        if(state.importProgress.message.isNotEmpty())Text(state.importProgress.message)
        if(importing)LinearProgressIndicator(Modifier.fillMaxWidth())
        state.importProgress.failures.forEach {Text(it,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)}
        if(state.importProgress.message.contains("重试"))TextButton(onClick=vm::retryPlaylistSave){Text("重试保存歌单")}
        if(detail.songs.isEmpty())GlassPanel {Column(Modifier.fillMaxWidth().padding(vertical=20.dp),horizontalAlignment=Alignment.CenterHorizontally) {
            Icon(Icons.Outlined.Headphones,null,Modifier.size(32.dp),tint=RunOrange)
            Text("歌单建好了，装进喜欢的歌吧。",modifier=Modifier.padding(top=12.dp))
        }}
        detail.songs.forEachIndexed {index,song->
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Text((index+1).toString().padStart(2,'0'),Modifier.padding(end=12.dp),fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                Column(Modifier.weight(1f)){Text(song.title,fontWeight=FontWeight.Medium);Text("${song.artist} · ${duration(song.durationMillis)}",style=MaterialTheme.typography.bodySmall)}
                TextButton(onClick={vm.usePlaylist(detail.songs,play=true);vm.playSong(song.id)}){Text("播放")}
            }
            HorizontalDivider(color=MaterialTheme.colorScheme.outline.copy(alpha=.25f))
        }
        Button(onClick={vm.usePlaylist(detail.songs,play=true)},enabled=detail.songs.isNotEmpty(),modifier=Modifier.fillMaxWidth()){Text("播放歌单")}
        OutlinedTextField(name,{name=it},label={Text("歌单名称")},singleLine=true,enabled=!importing,modifier=Modifier.fillMaxWidth())
        TextButton(onClick={vm.renamePlaylist(detail.playlist.id,name)},enabled=name.isNotBlank() && !importing){Text("保存名称")}
        TextButton(onClick={confirmDelete=true},enabled=!importing){Text("删除歌单",color=MaterialTheme.colorScheme.error)}
    }
    if(confirmDelete)AlertDialog(onDismissRequest={confirmDelete=false},title={Text("删除这个歌单？")},text={Text("音乐文件仍保留。")},confirmButton={TextButton(onClick={confirmDelete=false;vm.deletePlaylist(detail.playlist.id)}){Text("确认删除")}},dismissButton={TextButton(onClick={confirmDelete=false}){Text("取消")}})
}
@Composable fun FullDialog(title:String,close:()->Unit,canClose:Boolean=true,compact:Boolean=false,overlay:@Composable BoxScope.()->Unit={DialogVoiceCaption()},content:@Composable ColumnScope.()->Unit) {
    Dialog(onDismissRequest={if(canClose)close()},properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Surface(Modifier.fillMaxWidth(.92f).then(if(compact)Modifier.heightIn(max=620.dp) else Modifier.fillMaxHeight(.87f)),shape=RoundedCornerShape(25.dp),color=Color(0xF2F2F9F9),border=BorderStroke(1.dp,Color.White.copy(alpha=.85f))) {
            Box(Modifier.fillMaxWidth().then(if(compact)Modifier else Modifier.fillMaxHeight()).windowInsetsPadding(WindowInsets.safeDrawing)) {
              Column(Modifier.fillMaxWidth().then(if(compact)Modifier else Modifier.fillMaxHeight())) {
                Row(Modifier.fillMaxWidth().padding(horizontal=15.dp,vertical=12.dp),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {Text(title,style=MaterialTheme.typography.titleLarge,modifier=Modifier.weight(1f));TextButton(onClick=close,enabled=canClose,modifier=Modifier.semantics {contentDescription="关闭窗口"}) {Text("关闭")}}
                HorizontalDivider(color=Color.White.copy(alpha=.8f))
                androidx.compose.foundation.rememberScrollState().let {scroll->Column(Modifier.weight(1f,fill=!compact).fillMaxWidth().verticalScroll(scroll).padding(horizontal=18.dp,vertical=12.dp),verticalArrangement=Arrangement.spacedBy(12.dp),content=content)}
              }
              overlay()
            }
        }
    }
}

@Composable private fun AlbumIcon() {
    Surface(Modifier.size(48.dp),shape=RoundedCornerShape(14.dp),color=LuoBlue.copy(alpha=.18f),border=BorderStroke(1.dp,LuoBlue.copy(alpha=.3f))) {
        Box(contentAlignment=Alignment.Center) {Icon(Icons.Outlined.MusicNote,null,tint=RunOrange)}
    }
}
@Composable private fun CompactPlayer(state:AppUiState,vm:AppViewModel) {
    var expanded by rememberSaveable {mutableStateOf(false)}
    val song=state.music.queue.getOrNull(state.music.index)
    GlassPanel {
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Outlined.Headphones,null,tint=RunOrange)
            Column(Modifier.weight(1f).clickable {expanded=true}) {
                Text(song?.title ?: "还没有音乐",maxLines=1,fontWeight=FontWeight.Medium)
                Text(if(state.music.playing)"播放中" else "等待播放",fontSize=10.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick=vm::toggleMusic,enabled=song!=null) {Icon(if(state.music.playing)Icons.Outlined.Pause else Icons.Outlined.PlayArrow,if(state.music.playing)"暂停播放" else "播放")}
            IconButton(onClick=vm::next,enabled=song!=null) {Icon(Icons.Outlined.SkipNext,"下一首")}
        }
        if(state.music.error.isNotEmpty())Text(state.music.error,color=MaterialTheme.colorScheme.error)
    }
    if(expanded)FullDialog("随身听",{expanded=false},compact=true) {MiniPlayer(state,vm)}
}
