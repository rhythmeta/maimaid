package org.rhythmeta.maimaid.ui.best

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal object Best50ImageShare {
    /** Copies the original WebP into the gallery, rolling back an incomplete save on failure or cancellation. */
    suspend fun saveToGallery(context: Context, image: File): Uri = withContext(Dispatchers.IO) {
        currentCoroutineContext().ensureActive()
        if (!image.isFile || image.length() == 0L) throw IOException("Best image is missing or empty")
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "maimaid-best50-${System.currentTimeMillis()}.webp")
            put(MediaStore.Images.Media.MIME_TYPE, "image/webp")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/maimaid")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("Unable to create gallery image")
        try {
            image.inputStream().use { input ->
                val output = resolver.openOutputStream(uri, "w")
                    ?: throw IOException("Unable to open gallery image")
                output.use {
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        it.write(buffer, 0, count)
                    }
                }
            }
            currentCoroutineContext().ensureActive()
            val published = resolver.update(
                uri,
                ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) },
                null,
                null,
            )
            if (published != 1) throw IOException("Unable to publish gallery image")
            uri
        } catch (failure: Throwable) {
            // Resolver deletion is synchronous, so cancellation cannot skip this rollback.
            runCatching { resolver.delete(uri, null, null) }
                .exceptionOrNull()
                ?.let(failure::addSuppressed)
            throw failure
        }
    }

    fun chooserIntent(context: Context, image: File): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", image)
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "image/webp"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TITLE, "maimaid Best 50")
            // The Sharesheet needs a granted ClipData URI to load its image preview;
            // EXTRA_STREAM continues to deliver the original WebP to the chosen app.
            clipData = ClipData.newUri(context.contentResolver, "maimaid Best 50", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        // createChooser propagates the target's ClipData and URI grant to the chooser.
        return Intent.createChooser(share, null)
    }
}
