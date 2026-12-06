package com.luotianyi.running.nativeapp.data

import android.content.Context
import android.net.Uri
import java.io.File
import java.util.UUID
import java.util.zip.ZipInputStream
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Extract to generated private filenames; archive paths never become filesystem paths. */
suspend fun extractMusicZip(context:Context,uri:Uri,importer:suspend(List<Uri>,(ImportProgress)->Unit)->List<SongEntity>,progress:(ImportProgress)->Unit):List<SongEntity> = withContext(Dispatchers.IO) {
    val folder=File(context.cacheDir,"zip-${UUID.randomUUID()}").apply {mkdirs()}
    val audio=setOf("mp3","wav","flac","m4a","aac","ogg","opus","wma")
    try {
        var bytes=0L;var entries=0;val files=mutableListOf<Uri>()
        context.contentResolver.openInputStream(uri)?.use {input->ZipInputStream(input).use {zip->
            while(true) {
                currentCoroutineContext().ensureActive()
                val entry=zip.nextEntry ?: break
                require(++entries<=5000) {"压缩包文件过多（最多5000项）"}
                val name=entry.name.replace('\\','/')
                val accepted=!entry.isDirectory && !name.startsWith("__MACOSX/") && name.substringAfterLast('.').lowercase() in audio
                if(!accepted){
                    val buffer=ByteArray(64*1024)
                    while(true){currentCoroutineContext().ensureActive();val n=zip.read(buffer);if(n<0)break;bytes+=n;require(bytes<=2L*1024*1024*1024){"解压内容超过2GB限制"}}
                    zip.closeEntry();continue
                }
                require(files.size<500) {"单次最多导入500首音频"}
                val file=File(folder,"${files.size}.${name.substringAfterLast('.').lowercase()}")
                file.outputStream().use {output->
                    val buffer=ByteArray(64*1024);var fileBytes=0L
                    while(true) {currentCoroutineContext().ensureActive();val n=zip.read(buffer);if(n<0)break;bytes+=n;fileBytes+=n
                        require(bytes<=2L*1024*1024*1024 && fileBytes<=512L*1024*1024) {"解压音频超过大小限制（单首512MB、合计2GB）"};output.write(buffer,0,n)}
                }
                // Preserve the leaf title only, never the archive directory.
                val titled=File(folder,"${files.size}-${name.substringAfterLast('/').replace(Regex("[^\\p{L}\\p{N} ._()-]"),"_").takeLast(150)}")
                check(file.renameTo(titled));files.add(Uri.fromFile(titled));zip.closeEntry()
                progress(ImportProgress(running=true,message="已读取 ${files.size} 首音频"))
            }
        }} ?: error("压缩包无法读取")
        require(files.isNotEmpty()) {"压缩包中没有可导入的音频"}
        importer(files,progress)
    } finally {folder.deleteRecursively()}
}
