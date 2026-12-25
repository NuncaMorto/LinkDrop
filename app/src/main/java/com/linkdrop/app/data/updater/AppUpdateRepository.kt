package com.linkdrop.app.data.updater

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.linkdrop.app.BuildConfig
import com.linkdrop.app.data.local.SecureTokenStore
import com.linkdrop.app.data.local.UserPreferencesRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

data class AppReleaseInfo(
    val tagName: String,
    val versionName: String,
    val releaseName: String,
    val changelog: String,
    val assetId: Long,
    val assetName: String,
    val assetApiUrl: String,
    val assetBrowserUrl: String,
    val assetSizeBytes: Long,
    val isNewerThanCurrent: Boolean
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val release: AppReleaseInfo) : UpdateCheckResult
    data class UpToDate(val currentVersion: String) : UpdateCheckResult
    data class AuthRequired(val message: String) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

sealed interface ApkDownloadState {
    data class Downloading(val progress: Float, val bytesRead: Long, val totalBytes: Long) : ApkDownloadState
    data class ReadyToInstall(val apkFile: File, val contentUri: Uri) : ApkDownloadState
    data class Failed(val message: String) : ApkDownloadState
}

@Singleton
class AppUpdateRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val json: Json,
    private val preferencesRepository: UserPreferencesRepository,
    private val secureTokenStore: SecureTokenStore
) {
    internal var githubApiBaseUrl: String = "https://api.github.com"

    suspend fun checkForUpdate(
        currentVersionName: String = BuildConfig.VERSION_NAME
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val prefs = preferencesRepository.preferences.first()
        val owner = prefs.githubRepoOwner.ifBlank { BuildConfig.GITHUB_OWNER }
        val repo = prefs.githubRepoName.ifBlank { BuildConfig.GITHUB_REPO }
        val token = secureTokenStore.getGithubToken()

        val requestBuilder = Request.Builder()
            .url("${githubApiBaseUrl.trimEnd('/')}/repos/$owner/$repo/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
        if (token.isNotBlank()) {
            requestBuilder.header("Authorization", "Bearer $token")
        }

        val response = runCatching { okHttpClient.newCall(requestBuilder.build()).execute() }
            .getOrElse { e ->
                return@withContext UpdateCheckResult.Error(
                    "Sem conexão ao verificar atualizações: ${e.localizedMessage}"
                )
            }

        response.use { resp ->
            preferencesRepository.setLastUpdateCheck(System.currentTimeMillis())

            if (resp.code == 401 || resp.code == 403 || (resp.code == 404 && token.isBlank())) {
                return@withContext UpdateCheckResult.AuthRequired(
                    "Repositório privado ($owner/$repo). Adicione um GitHub Token (read-only) em Ajustes → Atualizações do App."
                )
            }
            if (resp.code == 404) {
                return@withContext UpdateCheckResult.UpToDate(currentVersionName)
            }
            if (!resp.isSuccessful) {
                return@withContext UpdateCheckResult.Error("GitHub retornou HTTP ${resp.code}.")
            }

            val body = resp.body.string()
            val root = runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull()
                ?: return@withContext UpdateCheckResult.Error("Resposta inválida do GitHub.")

            val tagName = (root["tag_name"] as? JsonPrimitive)?.content.orEmpty()
            val cleanVersion = tagName.removePrefix("v").removePrefix("V").trim()
            val releaseName = (root["name"] as? JsonPrimitive)?.content.orEmpty().ifBlank { tagName }
            val changelog = (root["body"] as? JsonPrimitive)?.content.orEmpty()
            val assets = root["assets"] as? JsonArray

            val deviceAbis = Build.SUPPORTED_ABIS?.toList().orEmpty()
            val apkAsset = pickBestApkAsset(assets, deviceAbis)
                ?: return@withContext UpdateCheckResult.Error("Release $tagName não contém um arquivo .apk.")

            val isNewer = compareVersions(cleanVersion, currentVersionName) > 0
            val info = AppReleaseInfo(
                tagName = tagName,
                versionName = cleanVersion,
                releaseName = releaseName,
                changelog = changelog,
                assetId = apkAsset.id,
                assetName = apkAsset.name,
                assetApiUrl = apkAsset.apiUrl,
                assetBrowserUrl = apkAsset.browserUrl,
                assetSizeBytes = apkAsset.size,
                isNewerThanCurrent = isNewer
            )

            if (isNewer) {
                UpdateCheckResult.UpdateAvailable(info)
            } else {
                UpdateCheckResult.UpToDate(currentVersionName)
            }
        }
    }

    fun downloadReleaseApk(release: AppReleaseInfo): Flow<ApkDownloadState> = flow {
        val token = secureTokenStore.getGithubToken()
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        updatesDir.listFiles()?.forEach { it.delete() }

        val safeFileName = sanitizeFileName(
            release.assetName.ifBlank { "LinkDrop-${release.versionName}.apk" }
        )
        val targetFile = File(updatesDir, safeFileName)
        if (!targetFile.canonicalPath.startsWith(updatesDir.canonicalPath + File.separator)) {
            emit(ApkDownloadState.Failed("Nome de arquivo APK inválido."))
            return@flow
        }

        // For private repos, GitHub requires downloading via the Asset API URL with Accept: application/octet-stream
        val useApiUrl = token.isNotBlank() && release.assetApiUrl.isNotBlank()
        val initialUrl = if (useApiUrl) release.assetApiUrl else release.assetBrowserUrl
        val apiHost = githubApiBaseUrl.toHttpUrlOrNull()?.host

        // Dedicated client so Authorization header is NEVER forwarded across hosts (e.g. to S3 signed URL)
        val downloadClient = okHttpClient.newBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .build()

        try {
            val finalResp = executeWithSafeRedirects(
                client = downloadClient,
                startUrl = initialUrl,
                token = if (useApiUrl) token else "",
                allowedAuthHost = apiHost,
                allowLoopbackHttp = githubApiBaseUrl.startsWith("http://localhost") ||
                    githubApiBaseUrl.startsWith("http://127.0.0.1")
            )

            finalResp.use { resp ->
                if (!resp.isSuccessful) {
                    throw IOException("Erro HTTP ${resp.code} ao baixar atualização.")
                }
                val body = resp.body
                val total = body.contentLength().takeIf { it > 0L } ?: release.assetSizeBytes
                var bytesRead = 0L
                var lastEmit = 0L

                body.byteStream().use { input ->
                    targetFile.outputStream().use { output ->
                        val buffer = ByteArray(32 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            bytesRead += read
                            val now = System.currentTimeMillis()
                            if (now - lastEmit >= 120L) {
                                lastEmit = now
                                val progress = if (total > 0L) (bytesRead.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                                emit(ApkDownloadState.Downloading(progress, bytesRead, total))
                            }
                        }
                    }
                }
            }

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                targetFile
            )
            emit(ApkDownloadState.ReadyToInstall(targetFile, uri))
        } catch (e: Exception) {
            targetFile.delete()
            emit(ApkDownloadState.Failed(e.localizedMessage ?: "Falha ao baixar atualização"))
        }
    }.flowOn(Dispatchers.IO)

    private fun executeWithSafeRedirects(
        client: OkHttpClient,
        startUrl: String,
        token: String,
        allowedAuthHost: String?,
        allowLoopbackHttp: Boolean,
        maxHops: Int = 5
    ): Response {
        var currentUrl = startUrl
        for (hop in 0..maxHops) {
            val parsedUrl = currentUrl.toHttpUrlOrNull()
                ?: throw IOException("URL de download inválida.")
            val isLoopback = parsedUrl.host == "localhost" || parsedUrl.host == "127.0.0.1"
            if (!parsedUrl.isHttps && !(allowLoopbackHttp && isLoopback)) {
                throw IOException("Redirecionamento inseguro bloqueado (HTTPS obrigatório).")
            }

            val reqBuilder = Request.Builder()
                .url(parsedUrl)
                .header("Accept", "application/octet-stream")
            // Attach Bearer token ONLY on hop 0 and ONLY when targeting the GitHub API host
            if (hop == 0 && token.isNotBlank() && (allowedAuthHost == null || parsedUrl.host == allowedAuthHost)) {
                reqBuilder.header("Authorization", "Bearer $token")
            }

            val response = client.newCall(reqBuilder.build()).execute()
            if (response.isRedirect) {
                val location = response.header("Location")
                response.close()
                if (location.isNullOrBlank()) {
                    throw IOException("Redirecionamento vazio ao baixar APK.")
                }
                currentUrl = parsedUrl.resolve(location)?.toString()
                    ?: throw IOException("URL de redirecionamento inválida.")
            } else {
                return response
            }
        }
        throw IOException("Muitos redirecionamentos ao baixar APK.")
    }

    fun canRequestPackageInstalls(): Boolean =
        context.packageManager.canRequestPackageInstalls()

    fun buildUnknownSourcesSettingsIntent(): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun buildInstallApkIntent(apkUri: Uri): Intent =
        Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    private data class ParsedAsset(
        val id: Long,
        val name: String,
        val apiUrl: String,
        val browserUrl: String,
        val size: Long
    )

    private fun pickBestApkAsset(assets: JsonArray?, deviceAbis: List<String>): ParsedAsset? {
        if (assets == null) return null
        val apks = assets.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val name = (obj["name"] as? JsonPrimitive)?.content.orEmpty()
            if (!name.endsWith(".apk", ignoreCase = true)) return@mapNotNull null
            ParsedAsset(
                id = (obj["id"] as? JsonPrimitive)?.longOrNull ?: 0L,
                name = name,
                apiUrl = (obj["url"] as? JsonPrimitive)?.content.orEmpty(),
                browserUrl = (obj["browser_download_url"] as? JsonPrimitive)?.content.orEmpty(),
                size = (obj["size"] as? JsonPrimitive)?.longOrNull ?: 0L
            )
        }
        if (apks.isEmpty()) return null

        for (abi in deviceAbis) {
            apks.firstOrNull { it.name.contains(abi, ignoreCase = true) }?.let { return it }
        }
        apks.firstOrNull { it.name.contains("universal", ignoreCase = true) }?.let { return it }
        return apks.first()
    }

    companion object {
        fun sanitizeFileName(raw: String): String {
            val base = File(raw).name.replace(Regex("[^A-Za-z0-9._-]"), "_")
            return if (base.endsWith(".apk", ignoreCase = true)) base else "$base.apk"
        }

        fun compareVersions(candidate: String, current: String): Int {
            val a = candidate.removePrefix("v").removePrefix("V").split(".", "-", "_")
                .mapNotNull { it.toIntOrNull() }
            val b = current.removePrefix("v").removePrefix("V").split(".", "-", "_")
                .mapNotNull { it.toIntOrNull() }
            val maxLen = maxOf(a.size, b.size)
            for (i in 0 until maxLen) {
                val av = a.getOrElse(i) { 0 }
                val bv = b.getOrElse(i) { 0 }
                if (av != bv) return av.compareTo(bv)
            }
            return 0
        }
    }
}
