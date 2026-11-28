package org.rhythmeta.maimaid.ui.best

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Size
import androidx.core.content.FileProvider
import androidx.core.content.IntentCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.io.IOException
import kotlin.math.abs
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Verifies the system can read a preview without substituting a thumbnail for the shared WebP. */
@RunWith(AndroidJUnit4::class)
class Best50ImageShareTest {
    @Test
    fun savesOriginal4kWebpToTheGalleryAndPublishesIt() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val resolver = context.contentResolver
        val image = File.createTempFile("b50-gallery-original-", ".webp", context.cacheDir)
        var savedUri: Uri? = null
        try {
            val original = Bitmap.createBitmap(3840, 4524, Bitmap.Config.ARGB_8888)
            try {
                original.eraseColor(Color.rgb(47, 109, 195))
                image.outputStream().use { output ->
                    assertTrue(original.compress(lossyWebpFormat(), 90, output))
                }
            } finally {
                original.recycle()
            }

            val uri = Best50ImageShare.saveToGallery(context, image)
            savedUri = uri
            assertEquals("content", uri.scheme)
            assertEquals(MediaStore.AUTHORITY, uri.authority)
            assertEquals("image/webp", resolver.getType(uri))
            val projection = arrayOf(
                MediaStore.Images.Media.DISPLAY_NAME,
                MediaStore.Images.Media.RELATIVE_PATH,
                MediaStore.Images.Media.IS_PENDING,
                MediaStore.Images.Media.SIZE,
            )
            requireNotNull(resolver.query(uri, projection, null, null, null)).use { cursor ->
                assertTrue("saved image has a MediaStore record", cursor.moveToFirst())
                val name = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME))
                assertTrue(name.startsWith("maimaid-best50-") && name.endsWith(".webp"))
                assertEquals(
                    "${Environment.DIRECTORY_PICTURES}/maimaid",
                    cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Images.Media.RELATIVE_PATH)).trimEnd('/'),
                )
                assertEquals("save is published", 0, cursor.getInt(cursor.getColumnIndexOrThrow(MediaStore.Images.Media.IS_PENDING)))
                assertEquals(image.length(), cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)))
            }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            requireNotNull(resolver.openInputStream(uri)).use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            assertEquals("gallery keeps the 4K original width", 3840, bounds.outWidth)
            assertEquals("gallery keeps the original height", 4524, bounds.outHeight)
            requireNotNull(resolver.openInputStream(uri)).use { stream ->
                val saved = stream.readBytes()
                assertWebpContainer(saved)
                assertTrue("gallery stores the unchanged WebP bytes", image.readBytes().contentEquals(saved))
            }
            assertTrue("saving leaves the cached export available for sharing", image.isFile)
        } finally {
            savedUri?.let { resolver.delete(it, null, null) }
            image.delete()
        }
    }

    @Test
    fun missingGallerySourceFailsWithoutPublishingAnImage() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val missing = File.createTempFile("b50-gallery-missing-", ".webp", context.cacheDir)
        assertTrue(missing.delete())
        var failure: IOException? = null
        try {
            Best50ImageShare.saveToGallery(context, missing)
        } catch (error: IOException) {
            failure = error
        }
        assertNotNull("missing source reports a save failure", failure)
    }

    @Test
    fun chooserPreviewsAndSharesTheOriginal4kWebp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val image = File.createTempFile("b50-share-original-", ".webp", context.cacheDir)
        try {
            val original = Bitmap.createBitmap(3840, 4524, Bitmap.Config.ARGB_8888)
            try {
                original.eraseColor(Color.rgb(47, 109, 195))
                image.outputStream().use { output ->
                    assertTrue(original.compress(lossyWebpFormat(), 90, output))
                }
            } finally {
                original.recycle()
            }

            val chooser = Best50ImageShare.chooserIntent(context, image)
            val share = requireNotNull(IntentCompat.getParcelableExtra(chooser, Intent.EXTRA_INTENT, Intent::class.java))
            val uri = requireNotNull(IntentCompat.getParcelableExtra(share, Intent.EXTRA_STREAM, Uri::class.java))
            val resolver = context.contentResolver

            assertEquals(Intent.ACTION_CHOOSER, chooser.action)
            assertEquals(Intent.ACTION_SEND, share.action)
            assertEquals("image/webp", share.type)
            assertEquals("maimaid Best 50", share.getCharSequenceExtra(Intent.EXTRA_TITLE))
            assertEquals(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", image), uri)
            assertEquals("content", uri.scheme)
            assertEquals("image/webp", resolver.getType(uri))

            for (intent in listOf(share, chooser)) {
                assertTrue("read grant reaches ${intent.action}", intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
                assertEquals("no write access is granted", 0, intent.flags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                val clip = requireNotNull(intent.clipData)
                assertEquals(1, clip.itemCount)
                assertEquals(uri, clip.getItemAt(0).uri)
                assertTrue(clip.description.hasMimeType("image/webp"))
            }

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            requireNotNull(resolver.openInputStream(uri)).use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            assertEquals("shared image retains its original width", 3840, bounds.outWidth)
            assertEquals("shared image retains its original height", 4524, bounds.outHeight)
            requireNotNull(resolver.openInputStream(uri)).use { stream ->
                val shared = stream.readBytes()
                assertWebpContainer(shared)
                assertTrue("shared URI delivers the unchanged WebP bytes", image.readBytes().contentEquals(shared))
            }

            val decodedOriginal = requireNotNull(
                BitmapFactory.decodeFile(image.absolutePath, BitmapFactory.Options().apply { inSampleSize = 16 }),
            )
            val expectedPreviewColor = try {
                decodedOriginal.getPixel(decodedOriginal.width / 2, decodedOriginal.height / 2)
            } finally {
                decodedOriginal.recycle()
            }
            val thumbnail = resolver.loadThumbnail(uri, Size(320, 320), null)
            try {
                assertNotNull(thumbnail)
                assertTrue("preview has pixels", thumbnail.width > 0 && thumbnail.height > 0)
                assertTrue("preview is sampled", thumbnail.width < 3840 && thumbnail.height < 4524)
                val previewColor = thumbnail.getPixel(thumbnail.width / 2, thumbnail.height / 2)
                assertTrue(
                    "preview preserves the decoded original color",
                    listOf(
                        abs(Color.red(expectedPreviewColor) - Color.red(previewColor)),
                        abs(Color.green(expectedPreviewColor) - Color.green(previewColor)),
                        abs(Color.blue(expectedPreviewColor) - Color.blue(previewColor)),
                    ).all { it <= 2 },
                )
            } finally {
                thumbnail.recycle()
            }
        } finally {
            image.delete()
        }
    }

    @Suppress("DEPRECATION")
    private fun lossyWebpFormat(): Bitmap.CompressFormat =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            // On the app's minimum API 29, WEBP with quality 90 is lossy.
            Bitmap.CompressFormat.WEBP
        }

    private fun assertWebpContainer(bytes: ByteArray) {
        assertTrue("WebP has a complete container header", bytes.size >= 12)
        assertEquals("RIFF", bytes.copyOfRange(0, 4).toString(Charsets.US_ASCII))
        assertEquals("WEBP", bytes.copyOfRange(8, 12).toString(Charsets.US_ASCII))
    }
}
