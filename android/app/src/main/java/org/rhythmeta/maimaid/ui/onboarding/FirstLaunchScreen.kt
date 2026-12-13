package org.rhythmeta.maimaid.ui.onboarding

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.People
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import org.rhythmeta.maimaid.R
import org.rhythmeta.maimaid.core.data.CatalogSyncStatus
import org.rhythmeta.maimaid.ui.InitialCatalogState
import org.rhythmeta.maimaid.ui.components.CatalogDownloadProgressContent
import org.rhythmeta.maimaid.ui.components.SquircleExtension
import org.rhythmeta.maimaid.ui.components.catalogSyncStageText
import org.rhythmeta.maimaid.ui.components.squircleShape
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowBottomSheet

@Composable
fun InitialCatalogGate(
    state: InitialCatalogState,
    syncStatus: CatalogSyncStatus,
    totalDownloadBytes: Long?,
    onStartDownload: () -> Unit,
) {
    when (state) {
        InitialCatalogState.Determining -> Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MiuixTheme.colorScheme.background),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator()
        }
        InitialCatalogState.Required,
        InitialCatalogState.Synchronizing,
        -> FirstLaunchScreen(
            syncStatus = syncStatus,
            totalDownloadBytes = totalDownloadBytes,
            isSyncRequested = state == InitialCatalogState.Synchronizing,
            onStartDownload = onStartDownload,
        )
        InitialCatalogState.Ready -> Unit
    }
}

@Composable
fun FirstLaunchScreen(
    syncStatus: CatalogSyncStatus,
    totalDownloadBytes: Long?,
    isSyncRequested: Boolean,
    onStartDownload: () -> Unit,
) {
    val dark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val sheetColor = if (dark) Color(0xFF1C1C1E) else Color(0xFFF2F2F7)
    val accent = if (dark) Color(0xFF0091FF) else Color(0xFF007AFF)
    val secondary = if (dark) Color(0xFF9A9AA1) else Color(0xFF636366)
    WindowBottomSheet(
        show = true,
        allowDismiss = false,
        backgroundColor = sheetColor,
        dragHandleColor = sheetColor,
        cornerRadius = 40.dp,
        insideMargin = DpSize(16.dp, 0.dp),
    ) {
        Column(Modifier.navigationBarsPadding()) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(top = 38.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                OnboardingHero(accent, secondary)
                OnboardingFeatureList(accent, secondary, dark)
            }
            OnboardingBottomAction(
                syncStatus = syncStatus,
                totalDownloadBytes = totalDownloadBytes,
                isSyncRequested = isSyncRequested,
                onStartDownload = onStartDownload,
            )
        }
    }
}

@Composable
private fun OnboardingHero(accent: Color, secondary: Color) {
    Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = stringResource(R.string.onboarding_title_prefix),
                    style = MiuixTheme.textStyles.title1.copy(lineHeight = 36.sp),
                    fontWeight = FontWeight.Black,
                )
                Text(
                    text = stringResource(R.string.app_name),
                    style = MiuixTheme.textStyles.title1.copy(lineHeight = 36.sp),
                    fontWeight = FontWeight.Black,
                    color = accent,
                )
            }
            Spacer(Modifier.width(12.dp))
            val iconShape = squircleShape(21.dp)
            Box(
                modifier = Modifier
                    .size(82.dp)
                    .clip(iconShape)
                    .background(Color(0xFFF5F7F8))
                    .border(1.dp, MiuixTheme.colorScheme.onSurface.copy(alpha = 0.08f), iconShape),
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_launcher_foreground_art),
                    contentDescription = null,
                    // The adaptive launcher artwork includes a wide transparent safe zone.
                    modifier = Modifier.fillMaxSize().scale(1.45f),
                )
            }
        }
        Text(
            text = stringResource(R.string.onboarding_subtitle),
            style = MiuixTheme.textStyles.body1.copy(fontSize = 16.sp, lineHeight = 21.sp),
            color = secondary,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun OnboardingFeatureList(accent: Color, secondary: Color, dark: Boolean) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 20.dp,
        colors = CardDefaults.defaultColors(color = if (dark) Color(0xFF2C2C2E) else Color.White),
        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Column {
            OnboardingFeatureRow(
                accent = accent,
                secondary = secondary,
                icon = Icons.Rounded.Bolt,
                title = stringResource(R.string.onboarding_feature_fast_scan),
                detail = stringResource(R.string.onboarding_feature_fast_scan_detail),
            )
            OnboardingDivider()
            OnboardingFeatureRow(
                accent = accent,
                secondary = secondary,
                icon = Icons.Rounded.Lock,
                title = stringResource(R.string.onboarding_feature_local_offline),
                detail = stringResource(R.string.onboarding_feature_local_offline_detail),
            )
            OnboardingDivider()
            OnboardingFeatureRow(
                accent = accent,
                secondary = secondary,
                icon = Icons.Rounded.People,
                title = stringResource(R.string.onboarding_feature_multi_user),
                detail = stringResource(R.string.onboarding_feature_multi_user_detail),
            )
        }
    }
}

@Composable
private fun OnboardingFeatureRow(
    accent: Color,
    secondary: Color,
    icon: ImageVector,
    title: String,
    detail: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .padding(top = 2.dp)
                .size(26.dp)
                .squircleSurface(accent, 8.dp, SquircleExtension),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(23.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                text = title,
                style = MiuixTheme.textStyles.headline1.copy(lineHeight = 21.sp),
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = detail,
                style = MiuixTheme.textStyles.body2.copy(fontSize = 12.sp, lineHeight = 16.sp),
                fontWeight = FontWeight.Medium,
                color = secondary,
            )
        }
    }
}

@Composable
private fun OnboardingDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 44.dp)
            .height(0.5.dp)
            .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
    )
}

@Composable
private fun OnboardingBottomAction(
    syncStatus: CatalogSyncStatus,
    totalDownloadBytes: Long?,
    isSyncRequested: Boolean,
    onStartDownload: () -> Unit,
) {
    val isWorking = isSyncRequested ||
        syncStatus == CatalogSyncStatus.Checking ||
        syncStatus is CatalogSyncStatus.Downloading
    val context = LocalContext.current
    // Ask for notification permission right where the download starts, because the progress is
    // surfaced as an ongoing notification. The download itself runs either way.
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { onStartDownload() }
    val requestStart = {
        val needsNotificationPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        if (needsNotificationPermission) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onStartDownload()
        }
    }
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (syncStatus is CatalogSyncStatus.Downloading) {
            CatalogDownloadProgressContent(progress = syncStatus.progress)
        }
        if (totalDownloadBytes != null && totalDownloadBytes > 0L) {
            // The bar above tracks "getting the catalog ready"; this states how much the whole
            // first-run download is, including the artwork that keeps downloading afterwards.
            Text(
                text = stringResource(
                    R.string.catalog_sync_total_download_size,
                    Formatter.formatShortFileSize(context, totalDownloadBytes),
                ),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        Button(
            onClick = requestStart,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            enabled = !isWorking,
            colors = ButtonDefaults.buttonColorsPrimary(),
        ) {
            if (isWorking && syncStatus !is CatalogSyncStatus.Downloading) {
                CircularProgressIndicator(size = 20.dp, strokeWidth = 3.dp)
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = when (syncStatus) {
                    CatalogSyncStatus.Idle -> stringResource(R.string.onboarding_download_start)
                    CatalogSyncStatus.Checking -> stringResource(R.string.catalog_sync_checking)
                    is CatalogSyncStatus.Downloading -> catalogSyncStageText(syncStatus.progress.stage)
                    is CatalogSyncStatus.Failed -> stringResource(R.string.onboarding_download_retry)
                    is CatalogSyncStatus.Ready -> stringResource(R.string.onboarding_download_start)
                },
                style = MiuixTheme.textStyles.button,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
