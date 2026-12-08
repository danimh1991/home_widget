package com.danieta.homewidgets.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.FileProvider
import com.danieta.homewidgets.BuildConfig
import com.danieta.homewidgets.auth.AuthRepository
import com.danieta.homewidgets.data.AppPreferences
import com.danieta.homewidgets.model.ReleaseInfo
import com.danieta.homewidgets.network.WorkerApi
import com.danieta.homewidgets.network.await
import com.danieta.homewidgets.network.requireSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest

class UpdateManager(
    private val context: Context, private val http: OkHttpClient, private val worker: WorkerApi,
    private val auth: AuthRepository, private val preferences: AppPreferences,
) {
    suspend fun check(): ReleaseInfo? {
        val base = preferences.workerUrl() ?: return null
        val info = worker.release(base, auth.workerAccessToken(), preferences.releaseChannel())
        return info.takeIf { it.versionCode > BuildConfig.VERSION_CODE }
    }
    suspend fun downloadAndVerify(info: ReleaseInfo, onProgress: (Int) -> Unit = {}): Uri = withContext(Dispatchers.IO) {
        val base = requireNotNull(preferences.workerUrl())
        val request = Request.Builder().url("$base/api/v1/releases/${info.versionName}/download")
            .header("Authorization", "Bearer ${auth.workerAccessToken()}").build()
        val directory = File(context.cacheDir, "updates").apply { mkdirs() }
        val target = File(directory, "DanietaHomeWidgets-${info.versionName}.apk")
        http.newCall(request).await().requireSuccess().use { response ->
            val body = response.body; val total = body.contentLength().coerceAtLeast(1); var copied = 0L
            target.outputStream().use { output -> body.byteStream().use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) { val read = input.read(buffer); if (read < 0) break; output.write(buffer, 0, read); copied += read; onProgress((copied * 100 / total).toInt().coerceIn(0, 100)) }
            } }
        }
        val actual = target.inputStream().use { input ->
            val digest = MessageDigest.getInstance("SHA-256"); val buffer = ByteArray(64 * 1024)
            while (true) { val read = input.read(buffer); if (read < 0) break; digest.update(buffer, 0, read) }
            digest.digest().joinToString("") { "%02x".format(it) }
        }
        require(actual.equals(info.sha256, ignoreCase = true)) { "La suma SHA-256 de la APK no coincide" }
        val archive = context.packageManager.getPackageArchiveInfo(target.path, PackageManager.GET_SIGNING_CERTIFICATES)
            ?: error("La descarga no es una APK válida")
        require(archive.packageName == context.packageName) { "El Package ID no coincide" }
        val current = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
        val expectedSigners = current.signingInfo?.apkContentsSigners?.map { it.toByteArray().contentHashCode() }?.toSet()
        val archiveSigners = archive.signingInfo?.apkContentsSigners?.map { it.toByteArray().contentHashCode() }?.toSet()
        require(expectedSigners != null && expectedSigners == archiveSigners) { "La firma de actualización no coincide" }
        FileProvider.getUriForFile(context, "${context.packageName}.files", target)
    }
    fun installationIntent(uri: Uri) = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
}

