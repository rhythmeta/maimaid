package org.rhythmeta.maimaid.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.core.content.edit
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.rhythmeta.maimaid.core.AppContainer
import org.rhythmeta.maimaid.core.font.AppFontRepository
import org.rhythmeta.maimaid.ui.theme.AppThemeSettings
import java.io.File

class WidgetUpdateCoordinator(private val context: Context) {
    private val manager = AppWidgetManager.getInstance(context)
    private val provider = ComponentName(context, MaimaidWidgetReceiver::class.java)
    private val requests = MutableStateFlow(0L)
    private val published = MutableStateFlow(-1L)
    private val cache by lazy { context.getSharedPreferences("widget_rating", Context.MODE_PRIVATE) }
    private val fonts by lazy { AppFontRepository(context) }

    fun requestUpdate() {
        requests.updateAndGet { it + 1 }
    }

    suspend fun refreshAndAwait() {
        val request = requests.updateAndGet { it + 1 }
        withTimeoutOrNull(8_000) { published.first { it >= request } }
    }

    private fun avatarModel(container: AppContainer, snapshot: WidgetSnapshot) =
        container.presetAvatarRepository.profileAvatarModel(snapshot.avatarPath, snapshot.avatarUrl)

    suspend fun observe(container: AppContainer) = withContext(Dispatchers.IO) {
        // Restore only the rating. Read name and avatar from the active profile on every start.
        if (manager.getAppWidgetIds(provider).isNotEmpty()) {
            try {
                val profile = container.database.profileDao().activeProfile()
                if (profile != null && profile.id == cache.getString("profile", null) &&
                    profile.server == cache.getString("server", null)
                ) {
                    val rating = cache.getInt("rating", -1).takeIf { it >= 0 }
                    val snapshot = WidgetSnapshotBuilder.fromProfile(profile, rating)
                    val local = (avatarModel(container, snapshot) as? File)?.let { loadAvatar(it) }
                    manager.updateAppWidget(provider, context.ratingWidget(snapshot, local, null, null))
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w(TAG, "Could not restore widget", error)
            }
        }

        val snapshots = combine(container.profileRepository.activeProfile, container.standardBest50) { profile, best ->
            WidgetSnapshotBuilder.build(profile, best)
        }.distinctUntilChanged()
        combine(snapshots, container.appPreferencesRepository.themeSettings, requests, ::Triple)
            .collectLatest { (snapshot, settings, request) ->
                // A mismatch cancels any pending avatar load for the previous profile.
                if (snapshot == null) return@collectLatest
                try {
                    if (manager.getAppWidgetIds(provider).isNotEmpty()) {
                        render(container, snapshot, settings, request)
                    } else {
                        published.value = request
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    Log.e(TAG, "Could not update widget", error)
                }
            }
    }

    private suspend fun render(
        container: AppContainer,
        snapshot: WidgetSnapshot,
        settings: AppThemeSettings,
        request: Long,
    ) {
        val regular = fonts.resolveTypeface(settings.westernFont, settings.cjkFont, 400)
        val bold = fonts.resolveTypeface(settings.westernFont, settings.cjkFont, 700)
        suspend fun publish(avatar: Bitmap?) {
            val views = context.ratingWidget(snapshot, avatar, regular, bold)
            currentCoroutineContext().ensureActive()
            manager.updateAppWidget(provider, views)
        }

        val model = avatarModel(container, snapshot)
        val local = (model as? File)?.let { loadAvatar(it) }
        publish(local)
        cache.edit {
            putString("profile", snapshot.profileId)
            putString("server", snapshot.server)
            putInt("rating", snapshot.rating ?: -1)
        }
        // Keep the broadcast alive for the second frame when a preset is not cached yet.
        if (model is String) {
            loadAvatar(model)?.let { publish(it) }
        }
        published.value = request
    }

    private suspend fun loadAvatar(model: Any): Bitmap? {
        val request = ImageRequest.Builder(context).data(model).size(192).allowHardware(false).build()
        return context.imageLoader.execute(request).drawable?.toBitmap(config = Bitmap.Config.ARGB_8888)
    }

    private companion object {
        const val TAG = "MaimaidWidget"
    }
}
