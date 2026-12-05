package org.rhythmeta.maimaid.ui.settings

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.SetMeal
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.rhythmeta.maimaid.BuildConfig
import org.rhythmeta.maimaid.R
import org.rhythmeta.maimaid.core.network.BackendApiClient
import org.rhythmeta.maimaid.ui.navigation.AppDetail
import org.rhythmeta.maimaid.ui.components.rememberTopBarLazyListState
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun SettingsScreen(
    backendApiClient: BackendApiClient,
    contentTopPadding: Dp,
    showScannerBoundingBoxes: Boolean,
    onShowScannerBoundingBoxesChange: (Boolean) -> Unit,
    thirdPartyScoreSyncEnabled: Boolean,
    canSyncThirdPartyScores: Boolean,
    activeProfileIsChina: Boolean,
    activeProfileIsInternational: Boolean,
    canImportOtogame: Boolean,
    onThirdPartyScoreSyncEnabledChange: (Boolean) -> Unit,
    onOpenDetail: (AppDetail) -> Unit,
    onSendLogs: () -> Unit,
    onCheckUpdates: () -> Unit,
) {
    var backendAvailable by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(backendApiClient) {
        backendAvailable = backendApiClient.isHealthy()
    }
    LazyColumn(
        state = rememberTopBarLazyListState(),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = contentTopPadding,
            bottom = 96.dp,
        ),
    ) {
        item {
            SettingsSection(title = stringResource(R.string.settings_user_management)) {
                SettingsRow(
                    icon = Icons.Rounded.People,
                    title = stringResource(R.string.settings_profiles),
                    summary = stringResource(R.string.settings_profiles_description),
                    onClick = { onOpenDetail(AppDetail.Profiles) },
                )
            }
        }
        item {
            SettingsSection(title = stringResource(R.string.settings_data)) {
                SettingsRow(
                    icon = Icons.Rounded.Download,
                    title = stringResource(R.string.settings_static_data),
                    summary = stringResource(R.string.settings_static_data_description),
                    onClick = { onOpenDetail(AppDetail.StaticData) },
                )
                SettingsRow(
                    icon = Icons.Rounded.Cloud,
                    title = stringResource(R.string.settings_cloud),
                    summary = stringResource(R.string.settings_cloud_description),
                    onClick = { onOpenDetail(AppDetail.BackendAuth) },
                )
            }
        }
        item {
            SettingsSection(title = stringResource(R.string.settings_import)) {
                SettingsRow(
                    icon = Icons.Rounded.SetMeal,
                    title = stringResource(R.string.settings_diving_fish),
                    summary = stringResource(R.string.settings_diving_fish_description),
                    onClick = { onOpenDetail(AppDetail.DivingFishImport) },
                )
                SettingsRow(
                    icon = Icons.Rounded.AcUnit,
                    title = stringResource(R.string.settings_lxns),
                    summary = stringResource(R.string.settings_lxns_description),
                    onClick = { onOpenDetail(AppDetail.LxnsImport) },
                )
                if (activeProfileIsChina) {
                    SettingsRow(
                        icon = Icons.Rounded.QrCode2,
                        title = stringResource(R.string.settings_sgwcmaid),
                        summary = stringResource(R.string.settings_sgwcmaid_description),
                        onClick = { onOpenDetail(AppDetail.SgwcmaidImport) },
                    )
                }
                if (activeProfileIsInternational) {
                    SettingsRow(
                        icon = Icons.Rounded.Language,
                        title = stringResource(R.string.settings_sdga),
                        summary = stringResource(R.string.settings_sdga_description),
                        onClick = { onOpenDetail(AppDetail.SdgaImport) },
                    )
                }
                SettingsRow(
                    icon = Icons.Rounded.Download,
                    title = stringResource(R.string.astrodx_title),
                    summary = stringResource(R.string.astrodx_settings_summary),
                    onClick = { onOpenDetail(AppDetail.AstroDxImport) },
                )
                if (canImportOtogame) {
                    SettingsRow(
                        icon = Icons.Rounded.History,
                        title = stringResource(R.string.settings_otogame),
                        summary = stringResource(R.string.settings_otogame_description),
                        onClick = { onOpenDetail(AppDetail.OtogameImport) },
                    )
                }
                SettingsToggleRow(
                    icon = Icons.Rounded.Sync,
                    title = stringResource(R.string.settings_score_sync),
                    summary = stringResource(R.string.settings_score_sync_description),
                    checked = thirdPartyScoreSyncEnabled,
                    enabled = canSyncThirdPartyScores,
                    onCheckedChange = onThirdPartyScoreSyncEnabledChange,
                )
            }
        }
        item {
            SettingsSection(title = stringResource(R.string.settings_appearance)) {
                SettingsRow(
                    icon = Icons.Rounded.Palette,
                    title = stringResource(R.string.settings_theme),
                    summary = stringResource(R.string.settings_theme_description),
                    onClick = { onOpenDetail(AppDetail.Appearance) },
                )
                SettingsToggleRow(
                    icon = Icons.Rounded.DocumentScanner,
                    title = stringResource(R.string.settings_scanner_boxes),
                    summary = stringResource(R.string.settings_scanner_boxes_description),
                    checked = showScannerBoundingBoxes,
                    onCheckedChange = onShowScannerBoundingBoxesChange,
                )
            }
        }
        item {
            SettingsSection(title = stringResource(R.string.settings_about)) {
                SettingsRow(
                    icon = Icons.Rounded.Download,
                    title = stringResource(R.string.update_check),
                    summary = stringResource(R.string.update_check_description),
                    onClick = onCheckUpdates,
                )
                SettingsHealthRow(available = backendAvailable)
                SettingsRow(
                    icon = Icons.Rounded.BugReport,
                    title = stringResource(R.string.settings_send_logs),
                    summary = stringResource(R.string.settings_send_logs_description),
                    onClick = onSendLogs,
                )
                SettingsValueRow(
                    icon = Icons.Rounded.Info,
                    title = stringResource(R.string.settings_version_label),
                )
            }
        }
    }
}

@Composable
private fun SettingsHealthRow(available: Boolean?) {
    val (status, color) = when (available) {
        null -> stringResource(R.string.settings_backend_status_checking) to MiuixTheme.colorScheme.onSurfaceVariantActions
        true -> stringResource(R.string.settings_backend_status_available) to androidx.compose.ui.graphics.Color(0xFF2E7D32)
        false -> stringResource(R.string.settings_backend_status_unavailable) to androidx.compose.ui.graphics.Color(0xFFC62828)
    }
    BasicComponent(
        title = stringResource(R.string.settings_backend_status),
        startAction = { SettingsPreferenceIcon(Icons.Rounded.Cloud) },
        endActions = {
            Text(text = status, style = MiuixTheme.textStyles.body2, color = color)
        },
    )
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    SmallTitle(text = title)
    SettingsGroup(content = content)
}

@Composable
private fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        insideMargin = PaddingValues(0.dp),
        cornerRadius = 14.dp,
        content = content,
    )
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    summary: String,
    onClick: () -> Unit,
) {
    ArrowPreference(
        title = title,
        summary = summary,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        startAction = { SettingsPreferenceIcon(icon) },
    )
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    summary: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    SwitchPreference(
        checked = checked,
        onCheckedChange = onCheckedChange,
        title = title,
        summary = summary,
        startAction = { SettingsPreferenceIcon(icon) },
        enabled = enabled,
    )
}

@Composable
private fun SettingsValueRow(
    icon: ImageVector,
    title: String,
) {
    BasicComponent(
        title = title,
        startAction = { SettingsPreferenceIcon(icon) },
        endActions = {
            Text(
                text = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantActions,
            )
        },
    )
}

@Composable
private fun SettingsPreferenceIcon(
    icon: ImageVector,
) {
    Icon(
        imageVector = icon,
        contentDescription = null,
        modifier = Modifier
            .padding(end = 6.dp)
            .size(24.dp),
        tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
    )
}
