package org.rhythmeta.maimaid.ui.util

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

internal object WebpImageExport {
    private const val WEBP_MIME_TYPE = "image/webp"

    /** Copies the original WebP, rolling back an incomplete save on failure or cancellation. */
    suspend fun saveToGallery(
        context: Context,
        image: File,
        fileNamePrefix: String,
        missingImageMessage: String,
    ): Uri = withContext(Dispatchers.IO) {
        currentCoroutineContext().ensureActive()
        if (!image.isFile || image.length() == 0L) throw IOException(missingImageMessage)
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "$fileNamePrefix-${System.currentTimeMillis()}.webp")
            put(MediaStore.Images.Media.MIME_TYPE, WEBP_MIME_TYPE)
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
            // Synchronous deletion rolls back the pending row even when the coroutine is cancelled.
            runCatching { resolver.delete(uri, null, null) }
                .exceptionOrNull()
                ?.let(failure::addSuppressed)
            throw failure
        }
    }

    fun chooserIntent(context: Context, image: File, title: String): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", image)
        val share = Intent(Intent.ACTION_SEND).apply {
            type = WEBP_MIME_TYPE
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TITLE, title)
            // ClipData lets the Sharesheet preview the original WebP with the same URI grant.
            clipData = ClipData.newUri(context.contentResolver, title, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(share, null)
    }
}
