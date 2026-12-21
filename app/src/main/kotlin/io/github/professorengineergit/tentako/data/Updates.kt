package io.github.professorengineergit.tentako.data

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.core.content.FileProvider
import androidx.core.content.edit
import io.github.professorengineergit.tentako.BuildConfig
import io.github.professorengineergit.tentako.features.repos.Release
import io.github.professorengineergit.tentako.features.repos.ReposJson
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

// github builds only
object Updates {
    const val REPO = "ProfessorEngineergit/tentako"
    private const val EVERY_MS = 12 * 60 * 60 * 1000L

    // these update the app themselves
    private val stores = setOf(
        "org.fdroid.fdroid", "org.fdroid.basic", "com.looker.droidify", "com.machiav3lli.fdroid",
        "dev.imranr.obtainium", "com.aurora.store", "com.android.vending", "in.sunilpaulmathew.izzyondroid",
    )

    data class Available(val version: String, val release: Release, val apk: String)

    sealed interface Download {
        data object Idle : Download
        data class Running(val progress: Float?) : Download
        data object Failed : Download
    }

    private val _offer = MutableStateFlow<Available?>(null)
    val offer: StateFlow<Available?> = _offer.asStateFlow()
    private val _download = MutableStateFlow<Download>(Download.Idle)
    val download: StateFlow<Download> = _download.asStateFlow()

    fun supported(context: Context): Boolean = BuildConfig.SELF_UPDATE && installer(context) !in stores

    private fun installer(context: Context): String? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            context.packageManager.getInstallSourceInfo(context.packageName).installingPackageName
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getInstallerPackageName(context.packageName)
        }
    }.getOrNull()

    private fun prefs(context: Context) = context.getSharedPreferences("updates", Context.MODE_PRIVATE)

    // "v1.4.0" -> [1, 4, 0]
    internal fun parts(version: String): List<Int> =
        version.trim().removePrefix("v").substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }

    internal fun newer(remote: String, local: String): Boolean {
        val a = parts(remote)
        val b = parts(local)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    // force: ignore interval and skipped version
    suspend fun check(context: Context, force: Boolean = false): Boolean {
        if (!supported(context)) return false
        val prefs = prefs(context)
        val now = System.currentTimeMillis()
        if (!force && now - prefs.getLong("lastCheck", 0) < EVERY_MS) return _offer.value != null
        val release = try {
            AppGraph.api.read("/repos/$REPO/releases/latest", refresh = true, parse = ReposJson::release).value
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return false
        }
        prefs.edit { putLong("lastCheck", now) }
        val apk = release.assets.firstOrNull { it.name.endsWith(".apk") }?.url ?: return false
        val version = release.tag.removePrefix("v")
        val skipped = !force && prefs.getString("skipped", null) == version
        val found = !release.draft && !release.prerelease && newer(version, BuildConfig.VERSION_NAME) && !skipped
        _offer.value = if (found) Available(version, release, apk) else null
        return found
    }

    fun auto(context: Context): Boolean = prefs(context).getBoolean("auto", true)

    fun setAuto(context: Context, on: Boolean) = prefs(context).edit { putBoolean("auto", on) }

    fun later() {
        _offer.value = null
    }

    fun skip(context: Context) {
        _offer.value?.let { prefs(context).edit { putString("skipped", it.version) } }
        _offer.value = null
    }

    suspend fun install(context: Context, offer: Available) {
        val manager = context.getSystemService(DownloadManager::class.java) ?: return run { _download.value = Download.Failed }
        val dir = File(context.getExternalFilesDir(null), "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val name = "tentako-${offer.version}.apk"
        val request = DownloadManager.Request(Uri.parse(offer.apk))
            .setTitle(name)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
            .setDestinationInExternalFilesDir(context, null, "updates/$name")
        val id = runCatching { manager.enqueue(request) }.getOrElse { _download.value = Download.Failed; return }
        _download.value = Download.Running(null)
        while (true) {
            delay(250)
            val (status, done, total) = manager.query(DownloadManager.Query().setFilterById(id))?.use { c ->
                if (!c.moveToFirst()) return@use null
                Triple(
                    c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)),
                    c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)),
                    c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)),
                )
            } ?: Triple(DownloadManager.STATUS_FAILED, 0L, 0L)
            when (status) {
                DownloadManager.STATUS_SUCCESSFUL -> break
                DownloadManager.STATUS_FAILED -> { _download.value = Download.Failed; return }
                else -> _download.value = Download.Running(if (total > 0) done.toFloat() / total else null)
            }
        }
        _download.value = Download.Idle
        openInstaller(context, File(dir, name))
    }

    fun openInstaller(context: Context, file: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val ask = Intent(AndroidSettings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
            runCatching { context.startActivity(ask.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            pending = file
            return
        }
        pending = null
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
        val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }.onFailure { _download.value = Download.Failed }
    }

    // waiting for the unknown apps switch
    @Volatile private var pending: File? = null

    fun resume(context: Context) {
        val file = pending ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && context.packageManager.canRequestPackageInstalls()) openInstaller(context, file)
    }
}
