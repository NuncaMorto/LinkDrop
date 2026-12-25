package com.linkdrop.app.feature.settings

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.linkdrop.app.BuildConfig
import com.linkdrop.app.core.designsystem.ExpressiveConnectedToggleRow
import com.linkdrop.app.core.designsystem.LinkDropTabTopBar
import com.linkdrop.app.core.designsystem.PlatformPill
import com.linkdrop.app.core.designsystem.ThemePaletteGrid
import com.linkdrop.app.core.designsystem.formatBytes
import com.linkdrop.app.core.designsystem.linkDropCardBorder
import com.linkdrop.app.domain.model.AppColorPalette
import com.linkdrop.app.domain.model.AppThemeMode
import com.linkdrop.app.domain.model.GifExportMode
import com.linkdrop.app.domain.model.PreferredVideoQuality
import com.linkdrop.app.domain.model.SocialPlatform

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onOpenLogin: (SocialPlatform) -> Unit,
    bottomContentPadding: PaddingValues
) {
    val prefs by viewModel.preferences.collectAsState()
    val sessions by viewModel.sessionStatus.collectAsState()
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val effectiveDark = when (prefs.themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LinkDropTabTopBar(
                title = "Ajustes",
                subtitle = "LinkDrop v${BuildConfig.VERSION_NAME} • ${prefs.githubRepoOwner}/${prefs.githubRepoName}",
                scrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 6.dp, bottom = bottomContentPadding.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Appearance & 9 Material 3 Themes
            SettingsSectionCard(
                title = "Aparência e Temas",
                icon = Icons.Rounded.Palette
            ) {
                Text("Modo de exibição", style = MaterialTheme.typography.labelLarge)
                ExpressiveConnectedToggleRow(
                    options = AppThemeMode.entries,
                    selectedOption = prefs.themeMode,
                    onSelect = viewModel::setThemeMode,
                    labelProvider = { it.displayName }
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Paleta Material 3", style = MaterialTheme.typography.labelLarge)
                    val paletteHint = when {
                        prefs.colorPalette == AppColorPalette.SYSTEM && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                            "Seguindo as cores dinâmicas (Material You) do sistema"
                        prefs.colorPalette == AppColorPalette.SYSTEM ->
                            "Material You disponível a partir do Android 12 (usando Índigo como padrão)"
                        else ->
                            "${prefs.colorPalette.displayName} • ${prefs.colorPalette.subtitle}"
                    }
                    Text(
                        text = paletteHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                ThemePaletteGrid(
                    selectedPalette = prefs.colorPalette,
                    darkTheme = effectiveDark,
                    onSelectPalette = viewModel::setColorPalette
                )
            }

            // 2. Downloads & Media Defaults
            SettingsSectionCard(
                title = "Downloads e Mídia",
                icon = Icons.Rounded.Tune
            ) {
                Text("Modo padrão para GIFs do X", style = MaterialTheme.typography.labelLarge)
                ExpressiveConnectedToggleRow(
                    options = GifExportMode.entries,
                    selectedOption = prefs.gifExportMode,
                    onSelect = viewModel::setGifExportMode,
                    labelProvider = {
                        when (it) {
                            GifExportMode.ASK -> "Escolher"
                            GifExportMode.MP4 -> "MP4"
                            GifExportMode.REAL_GIF -> ".GIF"
                        }
                    }
                )
                Text(
                    text = prefs.gifExportMode.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                Text("Qualidade padrão de vídeo", style = MaterialTheme.typography.labelLarge)
                ExpressiveConnectedToggleRow(
                    options = PreferredVideoQuality.entries,
                    selectedOption = prefs.preferredVideoQuality,
                    onSelect = viewModel::setPreferredVideoQuality,
                    labelProvider = {
                        when (it) {
                            PreferredVideoQuality.BEST -> "Máxima"
                            PreferredVideoQuality.P1080 -> "1080p"
                            PreferredVideoQuality.P720 -> "720p"
                        }
                    }
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                SettingsSwitchRow(
                    title = "Detectar link copiado automaticamente",
                    subtitle = "Exibe card rápido ao abrir o app com URL do X/Instagram",
                    checked = prefs.autoDetectClipboard,
                    onCheckedChange = viewModel::setAutoDetectClipboard
                )
            }

            // 3. Optional Accounts / Local Cookies
            SettingsSectionCard(
                title = "Contas conectadas (opcional)",
                icon = Icons.Rounded.AccountCircle
            ) {
                Text(
                    text = "Útil para Reels com login wall, Stories ou contas privadas que você segue. Cookies ficam apenas no aparelho.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                SessionRow(
                    platform = SocialPlatform.INSTAGRAM,
                    connected = sessions.instagramConnected,
                    onConnect = { onOpenLogin(SocialPlatform.INSTAGRAM) },
                    onDisconnect = { viewModel.disconnectPlatform(SocialPlatform.INSTAGRAM) }
                )

                SessionRow(
                    platform = SocialPlatform.X,
                    connected = sessions.xConnected,
                    onConnect = { onOpenLogin(SocialPlatform.X) },
                    onDisconnect = { viewModel.disconnectPlatform(SocialPlatform.X) }
                )
            }

            // 4. In-App Self-Updater from Public GitHub Releases
            SettingsSectionCard(
                title = "Atualizações do App",
                icon = Icons.Rounded.SystemUpdate
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Versão atual: v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Text(
                                text = "GitHub • ${prefs.githubRepoOwner}/${prefs.githubRepoName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (uiState.isCheckingAppUpdate) {
                        ContainedLoadingIndicator(modifier = Modifier.size(36.dp))
                    }
                }

                SettingsSwitchRow(
                    title = "Verificar automaticamente ao abrir",
                    subtitle = "Consulta novas GitHub Releases públicas em segundo plano",
                    checked = prefs.autoCheckUpdates,
                    onCheckedChange = viewModel::setAutoCheckUpdates
                )

                uiState.appUpdateMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                uiState.apkDownloadProgress?.let { progress ->
                    LinearWavyProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                val readyUri = uiState.readyApkUri
                val release = uiState.availableRelease

                if (readyUri != null) {
                    Button(
                        onClick = {
                            if (viewModel.appUpdateRepository.canRequestPackageInstalls()) {
                                context.startActivity(viewModel.appUpdateRepository.buildInstallApkIntent(readyUri))
                            } else {
                                context.startActivity(viewModel.appUpdateRepository.buildUnknownSourcesSettingsIntent())
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Rounded.SystemUpdate, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Instalar atualização agora")
                    }
                } else if (release != null) {
                    if (release.changelog.isNotBlank()) {
                        Text(
                            text = release.changelog.take(300),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    val sizeStr = formatBytes(release.assetSizeBytes)
                    val dlLabel = if (sizeStr.isNotEmpty()) {
                        "Baixar v${release.versionName} ($sizeStr)"
                    } else {
                        "Baixar v${release.versionName}"
                    }
                    Button(
                        onClick = viewModel::downloadAvailableUpdate,
                        enabled = uiState.apkDownloadProgress == null,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(dlLabel)
                    }
                }

                FilledTonalButton(
                    onClick = { viewModel.checkForAppUpdate(silent = false) },
                    enabled = !uiState.isCheckingAppUpdate,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Verificar atualizações agora")
                }
            }

            // 5. yt-dlp Engine Update
            SettingsSectionCard(
                title = "Motor de extração (yt-dlp)",
                icon = Icons.Rounded.Build
            ) {
                Text(
                    text = "Versão instalada: ${uiState.ytDlpVersion}",
                    style = MaterialTheme.typography.bodyMedium
                )
                uiState.ytDlpStatusMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                FilledTonalButton(
                    onClick = viewModel::updateYtDlpEngine,
                    enabled = !uiState.isUpdatingYtDlp,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (uiState.isUpdatingYtDlp) "Atualizando extrator..." else "Atualizar motor yt-dlp")
                }
            }

            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        border = linkDropCardBorder(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SessionRow(
    platform: SocialPlatform,
    connected: Boolean,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PlatformPill(platform = platform)
            Text(
                text = if (connected) "Conectado" else "Não conectado",
                style = MaterialTheme.typography.bodyMedium,
                color = if (connected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (connected) {
            OutlinedButton(onClick = onDisconnect) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Sair")
            }
        } else {
            FilledTonalButton(onClick = onConnect) {
                Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Conectar")
            }
        }
    }
}
