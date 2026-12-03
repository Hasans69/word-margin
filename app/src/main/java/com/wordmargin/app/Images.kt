package com.wordmargin.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min

/** Claude scales images down to about this size anyway, so sending more only costs time. */
private const val MAX_SIDE = 1568

fun bitmapToJpeg(src: Bitmap, rotationDegrees: Int): ByteArray {
    val scale = min(1f, MAX_SIDE.toFloat() / max(src.width, src.height))
    val m = Matrix().apply {
        postScale(scale, scale)
        if (rotationDegrees != 0) postRotate(rotationDegrees.toFloat())
    }
    val out = Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
    val bos = ByteArrayOutputStream()
    out.compress(Bitmap.CompressFormat.JPEG, 88, bos)
    return bos.toByteArray()
}

fun uriToJpeg(context: Context, uri: Uri): ByteArray {
    val source = ImageDecoder.createSource(context.contentResolver, uri)
    val bmp = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val side = max(info.size.width, info.size.height)
        if (side > MAX_SIDE * 2) decoder.setTargetSampleSize(side / MAX_SIDE)
    }
    return bitmapToJpeg(bmp, 0)
}
