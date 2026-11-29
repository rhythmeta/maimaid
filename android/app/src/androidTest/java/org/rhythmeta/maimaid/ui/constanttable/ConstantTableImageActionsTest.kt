package org.rhythmeta.maimaid.ui.constanttable

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.IntentCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ConstantTableImageActionsTest {
    @Test
    fun galleryAndShareKeepOriginalWebpAndGrantReadOnlyAccess() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val resolver = context.contentResolver
        val image = File.createTempFile("constant-table-actions-", ".webp", context.cacheDir)
        var savedUri: Uri? = null
        try {
            val bitmap = Bitmap.createBitmap(3840, 512, Bitmap.Config.ARGB_8888)
            try {
                bitmap.eraseColor(Color.rgb(117, 161, 142))
                image.outputStream().use { assertTrue(bitmap.compress(webpFormat(), 80, it)) }
            } finally {
                bitmap.recycle()
            }
            val uri = ConstantTableImageActions.saveToGallery(context, image)
            savedUri = uri
            assertEquals("image/webp", resolver.getType(uri))
            val projection = arrayOf(
                MediaStore.Images.Media.DISPLAY_NAME,
                MediaStore.Images.Media.RELATIVE_PATH,
                MediaStore.Images.Media.IS_PENDING,
            )
            requireNotNull(resolver.query(uri, projection, null, null, null)).use { cursor ->
                assertTrue(cursor.moveToFirst())
                val name = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME))
                assertTrue(name.startsWith("maimaid-constant-table-") && name.endsWith(".webp"))
                assertEquals(
                    "${Environment.DIRECTORY_PICTURES}/maimaid",
                    cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Images.Media.RELATIVE_PATH)).trimEnd('/'),
                )
                assertEquals(0, cursor.getInt(cursor.getColumnIndexOrThrow(MediaStore.Images.Media.IS_PENDING)))
            }
            requireNotNull(resolver.openInputStream(uri)).use { input ->
                assertTrue("gallery stores the original bytes", image.readBytes().contentEquals(input.readBytes()))
            }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            requireNotNull(resolver.openInputStream(uri)).use { BitmapFactory.decodeStream(it, null, bounds) }
            assertEquals(3840, bounds.outWidth)
            assertEquals(512, bounds.outHeight)

            val chooser = ConstantTableImageActions.chooserIntent(context, image)
            val share = requireNotNull(IntentCompat.getParcelableExtra(chooser, Intent.EXTRA_INTENT, Intent::class.java))
            val shareUri = requireNotNull(IntentCompat.getParcelableExtra(share, Intent.EXTRA_STREAM, Uri::class.java))
            assertEquals(Intent.ACTION_CHOOSER, chooser.action)
            assertEquals(Intent.ACTION_SEND, share.action)
            assertEquals("image/webp", share.type)
            for (intent in listOf(share, chooser)) {
                assertTrue(intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
                assertEquals(0, intent.flags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                val clip = requireNotNull(intent.clipData)
                assertEquals(shareUri, clip.getItemAt(0).uri)
                assertTrue(clip.description.hasMimeType("image/webp"))
            }
            requireNotNull(resolver.openInputStream(shareUri)).use { input ->
                assertTrue("share delivers the original bytes", image.readBytes().contentEquals(input.readBytes()))
            }
        } finally {
            savedUri?.let { resolver.delete(it, null, null) }
            image.delete()
        }
    }

    @Test
    fun missingSourceReportsFailure() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val image = File.createTempFile("constant-table-missing-", ".webp", context.cacheDir)
        assertTrue(image.delete())
        var failure: IOException? = null
        try {
            ConstantTableImageActions.saveToGallery(context, image)
        } catch (error: IOException) {
            failure = error
        }
        assertNotNull(failure)
    }

    @Suppress("DEPRECATION")
    private fun webpFormat(): Bitmap.CompressFormat =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSY
        else Bitmap.CompressFormat.WEBP
}
