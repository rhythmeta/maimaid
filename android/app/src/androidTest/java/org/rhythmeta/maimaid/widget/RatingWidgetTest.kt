package org.rhythmeta.maimaid.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.core.graphics.createBitmap
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.rhythmeta.maimaid.R

class RatingWidgetTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    @Test
    fun widgetLaunchMatchesAppIconWithoutNavigationOverrides() {
        val launcher = checkNotNull(context.packageManager.getLaunchIntentForPackage(context.packageName))
        val intent = context.widgetLaunchIntent()
        assertTrue("Expected $launcher, got $intent", intent.filterEquals(launcher))
        assertEquals(Intent.FLAG_ACTIVITY_NEW_TASK, intent.flags)
        assertNull(intent.extras)
        assertNull(intent.data)
    }

    @Test
    fun providerIsFixedSquare() {
        val component = ComponentName(context, MaimaidWidgetReceiver::class.java)
        val info = AppWidgetManager.getInstance(context).installedProviders.single { it.provider == component }
        assertEquals(AppWidgetProviderInfo.RESIZE_NONE, info.resizeMode)
        if (Build.VERSION.SDK_INT >= 31) {
            assertEquals(2, info.targetCellWidth)
            assertEquals(2, info.targetCellHeight)
        }
    }

    @Test
    fun reapplyingWithoutAvatarReclaimsSpaceAndReplacesOldProfile() {
        instrumentation.runOnMainSync {
            val snapshot = WidgetSnapshot("test", "Old", "jp", rating = 16313)
            val avatar = createBitmap(32, 32).apply { eraseColor(Color.RED) }
            val view = context.ratingWidget(snapshot, avatar, null, null).apply(context, FrameLayout(context))
            val image = view.findViewById<ImageView>(R.id.widget_content)
            fun pixels() = (image.drawable as BitmapDrawable).bitmap
            val side = pixels().width
            assertEquals(side, pixels().height)
            assertEquals(Color.RED, pixels().getPixel(side / 5, side / 5))
            assertEquals(View.GONE, view.findViewById<View>(R.id.widget_loading).visibility)

            val edited = snapshot.copy(profileName = "New Player", rating = 12000)
            context.ratingWidget(edited, null, null, null).reapply(context, view)
            assertTrue(image.contentDescription.startsWith("New Player"))
            assertTrue(image.contentDescription.contains("12000"))
            val result = pixels()
            val header = (side / 10..side / 3).flatMap { y ->
                (side / 12..side / 3).map { x -> result.getPixel(x, y) }
            }
            assertTrue(header.none { it == Color.RED })
            assertTrue(header.any { Color.alpha(it) > 0 })
        }
    }
}
