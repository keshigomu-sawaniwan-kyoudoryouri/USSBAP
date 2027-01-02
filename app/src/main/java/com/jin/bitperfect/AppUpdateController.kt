package com.jin.bitperfect

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.withResumed
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit

internal class AppUpdateController(
    private val activity: MainActivity,
    private val openInstallSettings: (Intent) -> Unit,
) {
    private data class Release(val tag: String, val url: String, val bytes: Long, val sha256: String?)
    private data class Version(val major: Int, val minor: Int, val patch: Int) : Comparable<Version> {
        override fun compareTo(other: Version): Int =
            compareValuesBy(this, other, { it.major }, { it.minor }, { it.patch })
    }

    private val preferences = activity.getSharedPreferences("app_updates", Context.MODE_PRIVATE)
    private var operation: Job? = null
    private var activeDialog: AlertDialog? = null
    private var waitingForPermission: Release? = null

    fun check(manual: Boolean) {
        if (!manual && preferences.getBoolean(SUPPRESS_STARTUP, false)) return
        if (operation?.isActive == true || activeDialog?.isShowing == true || waitingForPermission != null) return
        if (activity.packageName != RELEASE_PACKAGE) {
            if (manual) {
                showMessage("アップデート", "このビルドには公式APKを上書きできません。GitHub Releasesから公式版を入手できます。", link = true)
            }
            return
        }
        if (manual) showWorking("アップデートを確認中…")
        operation = activity.lifecycleScope.launch {
            val result = try {
                val release = withContext(Dispatchers.IO) { findUpdate() }
                Result.success(release)
            } catch (failure: CancellationException) {
                throw failure
            } catch (failure: Exception) {
                AppLogger.w("APP_UPDATE", "Release check failed", failure)
                Result.failure(failure)
            }
            activity.lifecycle.withResumed {
                dismissDialog()
                result.fold(
                    onSuccess = { release ->
                        when {
                            release != null -> showUpdate(release)
                            manual -> showMessage("アップデート", "現在のバージョンは最新版です（v${BuildConfig.VERSION_NAME}）。")
                        }
                    },
                    onFailure = {
                        if (manual) showMessage("アップデートを確認できません", "通信状況を確認し、もう一度お試しください。", link = true)
                    },
                )
            }
        }
    }

    fun onInstallSettingsReturned() {
        val release = waitingForPermission
        waitingForPermission = null
        if (!activity.packageManager.canRequestPackageInstalls()) {
            showMessage("インストールが許可されていません", "Androidの設定で、このアプリからのインストールを許可してください。APKを手動で入手することもできます。", link = true)
        } else if (release != null) {
            download(release)
        } else {
            // The activity may have been recreated while Android settings was open.
            check(manual = true)
        }
    }

    fun close() {
        operation?.cancel()
        dismissDialog()
    }

    private fun findUpdate(): Release? {
        val current = version(BuildConfig.VERSION_NAME) ?: throw IOException("Invalid installed version")
        val request = Request.Builder().url("https://api.github.com/repos/$REPOSITORY/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "USSBAP-Android")
            .build()
        return http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("GitHub HTTP ${response.code}")
            val body = response.body ?: throw IOException("No release metadata")
            val payload = body.byteStream().readNBytes(MAX_METADATA + 1)
            require(payload.size <= MAX_METADATA) { "Release metadata too large" }
            val json = JSONObject(payload.toString(Charsets.UTF_8))
            if (json.optBoolean("draft") || json.optBoolean("prerelease")) return@use null
            val tag = json.getString("tag_name")
            val latest = version(tag) ?: throw IOException("Invalid release tag")
            if (latest <= current) return@use null
            val expectedUrl = "$GITHUB/releases/download/$tag/app-release.apk"
            val assets = json.getJSONArray("assets")
            val apk = (0 until assets.length()).firstNotNullOfOrNull { index ->
                assets.optJSONObject(index)?.takeIf {
                    it.optString("name") == "app-release.apk" && it.optString("state") == "uploaded" &&
                        it.optString("browser_download_url") == expectedUrl
                }
            } ?: throw IOException("Release APK not found")
            val bytes = apk.optLong("size")
            require(bytes in 1..MAX_APK) { "Unexpected release APK size" }
            val sha = apk.optString("digest").takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:")
            if (sha != null && !sha.matches(Regex("[a-fA-F0-9]{64}"))) throw IOException("Invalid APK digest")
            Release(tag, expectedUrl, bytes, sha)
        }
    }

    private fun showUpdate(release: Release) {
        val checkbox = CheckBox(activity).apply {
            text = "今後、起動時に表示しない"
            isChecked = preferences.getBoolean(SUPPRESS_STARTUP, false)
            setOnCheckedChangeListener { _, checked ->
                preferences.edit().putBoolean(SUPPRESS_STARTUP, checked).apply()
            }
        }
        val container = dialogContent().apply {
            addView(TextView(activity).apply {
                text = "v${BuildConfig.VERSION_NAME} → ${release.tag}\n設定からいつでも確認できます。"
            })
            addView(checkbox)
        }
        show(AlertDialog.Builder(activity)
            .setTitle("アップデートがあります")
            .setView(container)
            .setNegativeButton("あとで", null)
            .setPositiveButton("アップデート") { _, _ -> beginInstall(release) })
    }

    private fun beginInstall(release: Release) {
        if (activity.packageManager.canRequestPackageInstalls()) {
            download(release)
        } else {
            waitingForPermission = release
            try {
                openInstallSettings(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${activity.packageName}")))
            } catch (failure: Exception) {
                waitingForPermission = null
                showMessage("インストールの設定を開けません", "GitHub ReleasesからAPKを手動で入手できます。", link = true)
            }
        }
    }

    private fun download(release: Release) {
        dismissDialog()
        val bar = ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100 }
        val label = TextView(activity).apply { text = "APKをダウンロード中… 0%" }
        show(AlertDialog.Builder(activity).setTitle("${release.tag} にアップデート")
            .setView(dialogContent().apply { addView(label); addView(bar) })
            .setCancelable(false)
            .setNegativeButton("キャンセル") { _, _ -> operation?.cancel() })
        operation = activity.lifecycleScope.launch {
            try {
                val apk = withContext(Dispatchers.IO) {
                    downloadAndVerify(release) { progress ->
                        activity.runOnUiThread {
                            bar.progress = progress
                            label.text = if (progress == 100) "APKと署名を確認中…" else "APKをダウンロード中… $progress%"
                        }
                    }
                }
                activity.lifecycle.withResumed {
                    dismissDialog()
                    install(apk)
                }
            } catch (failure: CancellationException) {
                throw failure
            } catch (failure: Exception) {
                AppLogger.w("APP_UPDATE", "Update download or install failed", failure)
                activity.lifecycle.withResumed {
                    dismissDialog()
                    showMessage("アップデートできませんでした", "APKを取得または検証できませんでした。設定から再試行できます。", link = true)
                }
            }
        }
    }

    private suspend fun downloadAndVerify(release: Release, progress: (Int) -> Unit): File {
        val dir = File(activity.cacheDir, "app-updates")
        check(dir.isDirectory || dir.mkdirs()) { "Cannot create update directory" }
        val apk = File(dir, "USSBAP-${release.tag}.apk")
        if (apk.isFile) {
            if (runCatching { verifyPackage(apk, release) }.isSuccess) {
                progress(100)
                return apk
            }
            apk.delete()
        }
        dir.listFiles()?.filter { it.name != apk.name }?.forEach { it.delete() }
        val temp = File.createTempFile("update-", ".apk", dir)
        try {
            val request = Request.Builder().url(release.url).header("User-Agent", "USSBAP-Android").build()
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("APK HTTP ${response.code}")
                val body = response.body ?: throw IOException("Empty APK response")
                body.byteStream().use { input ->
                    temp.outputStream().buffered().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var written = 0L
                        var displayed = 0
                        while (true) {
                            kotlin.coroutines.coroutineContext.ensureActive()
                            val count = input.read(buffer)
                            if (count < 0) break
                            written += count
                            if (written > release.bytes) throw IOException("APK larger than declared")
                            output.write(buffer, 0, count)
                            val percent = (written * 100 / release.bytes).toInt()
                            if (percent != displayed) { displayed = percent; progress(percent) }
                        }
                    }
                }
            }
            verifyPackage(temp, release)
            kotlin.coroutines.coroutineContext.ensureActive()
            if (!temp.renameTo(apk)) throw IOException("Cannot save update APK")
            return apk
        } finally {
            temp.delete()
        }
    }

    private fun verifyPackage(file: File, release: Release) {
        require(file.length() == release.bytes) { "Incomplete APK" }
        release.sha256?.let { expected ->
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    digest.update(buffer, 0, count)
                }
            }
            val actual = digest.digest().joinToString("") { "%02x".format(Locale.ROOT, it.toInt() and 0xff) }
            require(actual.equals(expected, ignoreCase = true)) { "APK checksum mismatch" }
        }
        val manager = activity.packageManager
        val flags = PackageManager.GET_SIGNING_CERTIFICATES
        @Suppress("DEPRECATION")
        val installed = manager.getPackageInfo(activity.packageName, flags)
        @Suppress("DEPRECATION")
        val update = manager.getPackageArchiveInfo(file.absolutePath, flags) ?: throw IOException("Invalid APK")
        val installedSigners = installed.signingInfo?.apkContentsSigners?.toSet().orEmpty()
        val updateSigners = update.signingInfo?.apkContentsSigners?.toSet().orEmpty()
        require(update.packageName == activity.packageName && update.longVersionCode > installed.longVersionCode &&
            version(update.versionName.orEmpty()) == version(release.tag) &&
            installedSigners.isNotEmpty() && installedSigners == updateSigners
        ) { "APK package, version or signature mismatch" }
    }

    private fun install(apk: File) {
        val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.updates", apk)
        activity.startActivity(Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        })
    }

    private fun showWorking(title: String) {
        show(AlertDialog.Builder(activity).setTitle(title).setView(dialogContent().apply {
            addView(ProgressBar(activity))
        }).setCancelable(false).setNegativeButton("キャンセル") { _, _ -> operation?.cancel() })
    }

    private fun showMessage(title: String, message: String, link: Boolean = false) {
        val builder = AlertDialog.Builder(activity).setTitle(title).setMessage(message).setPositiveButton("閉じる", null)
        if (link) builder.setNeutralButton("GitHub Releases") { _, _ ->
            runCatching { activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("$GITHUB/releases/latest"))) }
        }
        show(builder)
    }

    private fun show(builder: AlertDialog.Builder) {
        if (activity.isFinishing || activity.isDestroyed) return
        val dialog = builder.create()
        activeDialog = dialog
        dialog.setOnDismissListener { if (activeDialog === dialog) activeDialog = null }
        dialog.show()
    }

    private fun dismissDialog() {
        activeDialog?.dismiss()
        activeDialog = null
    }

    private fun dialogContent() = LinearLayout(activity).apply {
        val padding = (24 * resources.displayMetrics.density).toInt()
        orientation = LinearLayout.VERTICAL
        setPadding(padding, padding / 2, padding, padding / 2)
    }

    private fun version(value: String): Version? {
        val parts = Regex("^v?(\\d+)\\.(\\d+)\\.(\\d+)$").matchEntire(value)?.groupValues ?: return null
        return Version(parts[1].toIntOrNull() ?: return null, parts[2].toIntOrNull() ?: return null,
            parts[3].toIntOrNull() ?: return null)
    }

    private companion object {
        const val RELEASE_PACKAGE = "com.jin.bitperfect"
        const val REPOSITORY = "keshigomu-sawaniwan-kyoudoryouri/USSBAP"
        const val GITHUB = "https://github.com/$REPOSITORY"
        const val SUPPRESS_STARTUP = "suppress_startup_prompt"
        const val MAX_METADATA = 1024 * 1024
        const val MAX_APK = 512L * 1024 * 1024
        val http = OkHttpClient.Builder().followSslRedirects(false).connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS).callTimeout(15, TimeUnit.MINUTES).build()
    }
}
