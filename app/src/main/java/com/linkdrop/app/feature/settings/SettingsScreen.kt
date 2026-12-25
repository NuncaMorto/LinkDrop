package com.linkdrop.app.feature.settings

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.linkdrop.app.BuildConfig
import com.linkdrop.app.core.designsystem.ExpressiveConnectedToggleRow
import com.linkdrop.app.core.designsystem.PlatformPill
import com.linkdrop.app.core.designsystem.formatBytes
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
    val hasToken by viewModel.hasGithubToken.collectAsState()
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            MediumFlexibleTopAppBar(
                title = { Text("Ajustes", style = MaterialTheme.typography.headlineMedium) },
                subtitle = {
                    Text(
                        text = "LinkDrop v${BuildConfig.VERSION_NAME} • ${prefs.githubRepoOwner}/${prefs.githubRepoName}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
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
                .padding(top = 8.dp, bottom = bottomContentPadding.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. In-App Self-Updater from Private GitHub Repo
            SettingsSectionCard(title = "Atualizações do App (GitHub)") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Versão atual: v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Repo: ${prefs.githubRepoOwner}/${prefs.githubRepoName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (uiState.isCheckingAppUpdate) {
                        ContainedLoadingIndicator(modifier = Modifier.size(36.dp))
                    }
                }

                // Private Repo Token setup
                if (hasToken) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Token GitHub salvo localmente",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        OutlinedButton(onClick = viewModel::clearGithubToken) {
                            Text("Remover")
                        }
                    }
                } else {
                    Text(
                        text = "Como o repositório é privado, cole um Personal Access Token (Fine-grained, permissão Contents: Read-only) para puxar releases direto no celular:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = uiState.tokenInput,
                        onValueChange = viewModel::onTokenInputChange,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        placeholder = { Text("github_pat_...") },
                        leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                    FilledTonalButton(
                        onClick = viewModel::saveGithubToken,
                        enabled = uiState.tokenInput.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Salvar token com segurança")
                    }
                }

                SettingsSwitchRow(
                    title = "Verificar automaticamente ao abrir",
                    subtitle = "Consulta novas Releases do GitHub em segundo plano",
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
                    val dlLabel = if (sizeStr.isNotEmpty()) "Baixar v${release.versionName} ($sizeStr)" else "Baixar v${release.versionName}"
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

            // 2. Downloads & Media Defaults
            SettingsSectionCard(title = "Downloads e Mídia") {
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

                Spacer(Modifier.height(4.dp))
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

                SettingsSwitchRow(
                    title = "Detectar link copiado automaticamente",
                    subtitle = "Exibe card rápido ao abrir o app com URL do X/Instagram",
                    checked = prefs.autoDetectClipboard,
                    onCheckedChange = viewModel::setAutoDetectClipboard
                )
            }

            // 3. Optional Accounts / Local Cookies
            SettingsSectionCard(title = "Contas conectadas (opcional)") {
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

            // 4. yt-dlp Engine Update
            SettingsSectionCard(title = "Motor de extração (yt-dlp)") {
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

            // 5. Appearance
            SettingsSectionCard(title = "Aparência Expressive") {
                Text("Tema", style = MaterialTheme.typography.labelLarge)
                ExpressiveConnectedToggleRow(
                    options = AppThemeMode.entries,
                    selectedOption = prefs.themeMode,
                    onSelect = viewModel::setThemeMode,
                    labelProvider = { it.displayName }
                )

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    SettingsSwitchRow(
                        title = "Cores Dinâmicas (Material You)",
                        subtitle = "Adapta as cores do app ao papel de parede do S23 Ultra",
                        checked = prefs.dynamicColor,
                        onCheckedChange = viewModel::setDynamicColor
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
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
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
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
