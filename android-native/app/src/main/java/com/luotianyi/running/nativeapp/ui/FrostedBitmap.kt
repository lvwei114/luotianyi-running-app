package com.luotianyi.running.nativeapp.ui

import android.graphics.Bitmap
import kotlin.math.roundToInt

/** A small, cached CPU blur also works on Android 8–11. Never runs on the UI thread. */
internal fun frostedBitmap(source:Bitmap,amount:Int):Bitmap {
    if(amount<=0)return source
    val width=minOf(220,source.width)
    val height=(source.height.toDouble()/source.width*width).roundToInt().coerceAtLeast(1)
    val small=Bitmap.createScaledBitmap(source,width,height,true)
    var pixels=IntArray(width*height);small.getPixels(pixels,0,width,0,0,width,height)
    val radius=(amount*width/390.0*.65).roundToInt().coerceAtLeast(1)
    repeat(3) {
        val horizontal=IntArray(pixels.size)
        for(y in 0 until height)for(x in 0 until width) {
            var r=0;var g=0;var b=0
            for(k in -radius..radius){val p=pixels[y*width+(x+k).coerceIn(0,width-1)];r+=p ushr 16 and 255;g+=p ushr 8 and 255;b+=p and 255}
            val n=2*radius+1;horizontal[y*width+x]=(255 shl 24) or ((r/n) shl 16) or ((g/n) shl 8) or (b/n)
        }
        val vertical=IntArray(pixels.size)
        for(y in 0 until height)for(x in 0 until width) {
            var r=0;var g=0;var b=0
            for(k in -radius..radius){val p=horizontal[(y+k).coerceIn(0,height-1)*width+x];r+=p ushr 16 and 255;g+=p ushr 8 and 255;b+=p and 255}
            val n=2*radius+1;vertical[y*width+x]=(255 shl 24) or ((r/n) shl 16) or ((g/n) shl 8) or (b/n)
        }
        pixels=vertical
    }
    val blurred=Bitmap.createBitmap(pixels,width,height,Bitmap.Config.ARGB_8888)
    if(small!==source)small.recycle()
    return blurred
}
