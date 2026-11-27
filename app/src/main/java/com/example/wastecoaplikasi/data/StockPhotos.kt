package com.example.wastecoaplikasi.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException

internal fun createStockCameraPhoto(context: Context): Uri {
    val directory = File(context.cacheDir, "camera_photos").apply { mkdirs() }
    val file = File.createTempFile("food_", ".jpg", directory)
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

internal fun discardStockCameraPhoto(context: Context, uri: Uri) {
    if (uri.authority == "${context.packageName}.fileprovider" && uri.pathSegments.firstOrNull() == "camera_cache") {
        runCatching { context.contentResolver.delete(uri, null, null) }
    }
}

internal fun readStockPhoto(context: Context, uri: Uri): Bitmap? = runCatching {
    val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, size) }
    if (size.outWidth <= 0 || size.outHeight <= 0) return null

    val decode = BitmapFactory.Options().apply {
        inSampleSize = 1
        while (maxOf(size.outWidth, size.outHeight) / inSampleSize > 1024) inSampleSize *= 2
    }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decode) }
}.getOrNull()

internal fun persistStockPhoto(context: Context, sourceUri: Uri): String? {
    val saved = runCatching {
        val directory = File(context.filesDir, "food_photos").apply { mkdirs() }
        File.createTempFile("item_", ".img", directory)
    }.getOrNull() ?: return null

    return runCatching {
        val source = context.contentResolver.openInputStream(sourceUri)
            ?: throw IOException("Photo could not be opened")
        source.use { input -> saved.outputStream().use { output -> input.copyTo(output) } }
        val uri = Uri.fromFile(saved)
        val image = readStockPhoto(context, uri) ?: throw IOException("Photo could not be decoded")
        image.recycle()
        uri.toString()
    }.getOrElse {
        saved.delete()
        null
    }
}
