package com.linkdrop.app.data.downloader

import android.content.Context
import com.linkdrop.app.data.extractor.YtDlpExtractor
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GifConverter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val ytDlpExtractor: YtDlpExtractor
) {
    /**
     * Converts an MP4/WebM animation (such as an X/Twitter GIF) into a high-quality real .gif
     * using a 2-pass FFmpeg palettegen/paletteuse pipeline bundled via youtubedl-android.
     */
    suspend fun convertMp4ToGif(
        inputMp4: File,
        outputGif: File,
        fps: Int = 15,
        maxWidth: Int = 540
    ): File = withContext(Dispatchers.IO) {
        ytDlpExtractor.ensureFfmpegInitialized().getOrThrow()

        val ffmpegBinary = locateFfmpegBinary()
            ?: throw IOException("Binário FFmpeg local não encontrado para conversão de GIF.")

        val paletteFile = File.createTempFile("palette_", ".png", outputGif.parentFile)
        val libDir = File(context.noBackupFilesDir, "youtubedl-android/packages/ffmpeg/usr/lib")
        val nativeLibDir = File(context.applicationInfo.nativeLibraryDir)

        try {
            val filter = "fps=$fps,scale='min($maxWidth,iw)':-1:flags=lanczos"

            coroutineContext.ensureActive()
            runFfmpeg(
                binary = ffmpegBinary,
                libDirs = listOf(nativeLibDir, libDir),
                args = listOf(
                    "-y",
                    "-loglevel", "error",
                    "-i", inputMp4.absolutePath,
                    "-vf", "$filter,palettegen=stats_mode=diff",
                    paletteFile.absolutePath
                )
            )

            coroutineContext.ensureActive()
            runFfmpeg(
                binary = ffmpegBinary,
                libDirs = listOf(nativeLibDir, libDir),
                args = listOf(
                    "-y",
                    "-loglevel", "error",
                    "-i", inputMp4.absolutePath,
                    "-i", paletteFile.absolutePath,
                    "-lavfi", "$filter [x]; [x][1:v] paletteuse=dither=bayer:bayer_scale=5",
                    outputGif.absolutePath
                )
            )

            if (!outputGif.exists() || outputGif.length() == 0L) {
                throw IOException("Conversão de GIF não gerou arquivo de saída.")
            }
            outputGif
        } finally {
            paletteFile.delete()
        }
    }

    private fun locateFfmpegBinary(): File? {
        // Prioritize nativeLibraryDir (Android 10-17 W^X SELinux compliant) over noBackupFilesDir
        val candidates = listOf(
            File(context.applicationInfo.nativeLibraryDir, "libffmpeg.so"),
            File(context.noBackupFilesDir, "youtubedl-android/packages/ffmpeg/usr/bin/ffmpeg")
        )
        return candidates.firstOrNull { it.exists() && it.canExecute() }
            ?: candidates.firstOrNull { it.exists() }?.apply { setExecutable(true) }
    }

    private suspend fun runFfmpeg(binary: File, libDirs: List<File>, args: List<String>) = withContext(Dispatchers.IO) {
        val command = mutableListOf(binary.absolutePath).apply { addAll(args) }
        val pb = ProcessBuilder(command).redirectErrorStream(true)
        val ldPath = libDirs.filter { it.exists() }.joinToString(":") { it.absolutePath }
        if (ldPath.isNotEmpty()) {
            pb.environment()["LD_LIBRARY_PATH"] = ldPath
        }
        val process = pb.start()
        try {
            val outputBuilder = StringBuilder()
            val readerThread = Thread {
                runCatching {
                    process.inputStream.bufferedReader().use { reader ->
                        var line: String?
                        while (reader.readLine().also { line = it } != null) {
                            if (outputBuilder.length < 4096) {
                                outputBuilder.appendLine(line)
                            }
                        }
                    }
                }
            }.apply { isDaemon = true; start() }

            val finished = process.waitFor(120, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                throw IOException("FFmpeg excedeu o tempo limite (120s) na conversão de GIF.")
            }
            readerThread.join(2000)
            val exitCode = process.exitValue()
            if (exitCode != 0) {
                throw IOException("FFmpeg falhou (código $exitCode): ${outputBuilder.toString().takeLast(300)}")
            }
        } catch (e: CancellationException) {
            process.destroyForcibly()
            throw e
        }
    }
}
