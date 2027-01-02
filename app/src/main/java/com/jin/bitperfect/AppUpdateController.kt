package com.jin.bitperfect

import android.app.AlertDialog
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.withResumed
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
    private data class PendingDownload(val id: Long, val release: Release)

    private data class Version(val major: Int, val minor: Int, val patch: Int) : Comparable<Version> {
        override fun compareTo(other: Version): Int =
            compareValuesBy(this, other, { it.major }, { it.minor }, { it.patch })
    }

    private val preferences = activity.getSharedPreferences("app_updates", Context.MODE_PRIVATE)
    private var operation: Job? = null
    private var activeDialog: AlertDialog? = null
    private var waitingForPermission: Release? = null

    private val downloads by lazy { activity.getSystemService(DownloadManager::class.java) }

    fun resumePendingDownload(): Boolean {
        val pending = readPendingDownload() ?: return false
        if (operation?.isActive != true) observeDownload(pending)
        return true
    }

    fun check(manual: Boolean) {
        if (resumePendingDownload()) return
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

    private fun readPendingDownload(): PendingDownload? {
        val id = preferences.getLong("download_id", -1)
        if (id < 0) return null
        val tag = preferences.getString("download_tag", null) ?: return null
        val latest = version(tag) ?: return null
        val installed = version(BuildConfig.VERSION_NAME) ?: return null
        val size = preferences.getLong("download_bytes", 0)
        if (latest <= installed || size !in 1..MAX_APK) {
            clearDownload(id)
            return null
        }
        return PendingDownload(id, Release(tag, "$GITHUB/releases/download/$tag/app-release.apk", size,
            preferences.getString("download_sha", null)))
    }

    private fun clearDownload(id: Long) {
        if (preferences.getLong("download_id", -1) != id) return
        preferences.edit().remove("download_id").remove("download_tag").remove("download_bytes")
            .remove("download_sha").remove("download_support_dismissed").apply()
        runCatching { downloads.remove(id) }
    }

    private fun download(release: Release) {
        if (resumePendingDownload()) return
        try {
            val request = DownloadManager.Request(Uri.parse(release.url))
                .setTitle("USSBAP ${release.tag}")
                .setDescription("アップデートAPKをダウンロード中")
                .addRequestHeader("User-Agent", "USSBAP-Android")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
                .setDestinationInExternalFilesDir(activity, null,
                    "ussbap-update-${release.tag}-${java.util.UUID.randomUUID()}.apk")
            val id = downloads.enqueue(request)
            if (!preferences.edit().putLong("download_id", id).putString("download_tag", release.tag)
                    .putLong("download_bytes", release.bytes).putString("download_sha", release.sha256)
                    .putBoolean("download_support_dismissed", false).commit()) {
                downloads.remove(id)
                throw IOException("Could not save the download ID")
            }
            observeDownload(PendingDownload(id, release))
        } catch (failure: Exception) {
            AppLogger.w("APP_UPDATE", "Could not enqueue update", failure)
            showMessage("ダウンロードを開始できませんでした", "設定から再試行できます。", link = true)
        }
    }

    private fun observeDownload(pending: PendingDownload) {
        dismissDialog()
        val bar = ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100 }
        val label = TextView(activity).apply { text = "APKをダウンロード中…" }
        val support = supportPrompt()
        var supportDismissed = preferences.getBoolean("download_support_dismissed", false)
        support.visibility = View.GONE
        support.findViewWithTag<Button>("dismiss-support").setOnClickListener {
            preferences.edit().putBoolean("download_support_dismissed", true).apply()
            supportDismissed = true
            support.visibility = View.GONE
        }
        show(AlertDialog.Builder(activity).setTitle("${pending.release.tag} にアップデート")
            .setView(dialogContent().apply { addView(label); addView(bar); addView(support) })
            .setCancelable(false)
            .setNegativeButton("ダウンロードを中止") { _, _ ->
                operation?.cancel()
                clearDownload(pending.id)
            })
        operation = activity.lifecycleScope.launch {
            try {
                while (true) {
                    val (status, bytes) = withContext(Dispatchers.IO) {
                        downloads.query(DownloadManager.Query().setFilterById(pending.id))?.use { cursor ->
                            if (!cursor.moveToFirst()) throw IOException("Download not found")
                            val state = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                            val written = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                            state to written
                        } ?: throw IOException("Download query failed")
                    }
                    if (status == DownloadManager.STATUS_FAILED || bytes > pending.release.bytes) {
                        throw IOException("Download failed or exceeded the release size")
                    }
                    if (status == DownloadManager.STATUS_SUCCESSFUL) break
                    val percent = (bytes * 100 / pending.release.bytes).toInt().coerceIn(0, 99)
                    bar.progress = percent
                    label.text = if (status == DownloadManager.STATUS_PAUSED)
                        "接続待ち… $percent%" else "APKをダウンロード中… $percent%"
                    support.visibility = if (supportDismissed) View.GONE else View.VISIBLE
                    delay(750)
                }
                support.visibility = View.GONE
                bar.progress = 100
                label.text = "APKと署名を確認中…"
                val apk = withContext(Dispatchers.IO) { stageAndVerify(pending) }
                activity.lifecycle.withResumed {
                    dismissDialog()
                    install(apk)
                    clearDownload(pending.id)
                }
            } catch (failure: CancellationException) {
                throw failure
            } catch (failure: Exception) {
                AppLogger.w("APP_UPDATE", "Update download or install failed", failure)
                clearDownload(pending.id)
                activity.lifecycle.withResumed {
                    dismissDialog()
                    showMessage("アップデートできませんでした", "APKを取得または検証できませんでした。設定から再試行できます。", link = true)
                }
            }
        }
    }

    private fun supportPrompt() = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        val gap = (12 * resources.displayMetrics.density).toInt()
        setPadding(0, gap, 0, 0)
        addView(LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            addView(TextView(activity).apply {
                text = "USSBAPの開発を応援していただけませんか？"
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(Button(activity).apply {
                text = "×"
                contentDescription = "支援の案内を閉じる"
                tag = "dismiss-support"
                minWidth = 0
                minimumWidth = 0
            }, LinearLayout.LayoutParams((48 * resources.displayMetrics.density).toInt(), LinearLayout.LayoutParams.WRAP_CONTENT))
        })
        addView(Button(activity).apply {
            text = "Ko-fiで開発を応援"
            setOnClickListener {
                runCatching { activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SUPPORT_URL))) }
            }
        })
    }

    private suspend fun stageAndVerify(pending: PendingDownload): File {
        val dir = File(activity.cacheDir, "app-updates")
        check(dir.isDirectory || dir.mkdirs()) { "Cannot create update directory" }
        val apk = File(dir, "USSBAP-${pending.release.tag}.apk")
        val temp = File.createTempFile("update-", ".apk", dir)
        try {
            android.os.ParcelFileDescriptor.AutoCloseInputStream(downloads.openDownloadedFile(pending.id)).use { input ->
                temp.outputStream().buffered().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var written = 0L
                    while (true) {
                        kotlin.coroutines.coroutineContext.ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        written += count
                        if (written > pending.release.bytes) throw IOException("APK larger than declared")
                        output.write(buffer, 0, count)
                    }
                }
            }
            verifyPackage(temp, pending.release)
            kotlin.coroutines.coroutineContext.ensureActive()
            if (!temp.renameTo(apk)) throw IOException("Cannot save update APK")
            dir.listFiles()?.filter { it != apk && it != temp }?.forEach { it.delete() }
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
        const val SUPPORT_URL = "https://ko-fi.com/ussbapsupport"
        const val GITHUB = "https://github.com/$REPOSITORY"
        const val SUPPRESS_STARTUP = "suppress_startup_prompt"
        const val MAX_METADATA = 1024 * 1024
        const val MAX_APK = 512L * 1024 * 1024
        val http = OkHttpClient.Builder().followSslRedirects(false).connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS).callTimeout(15, TimeUnit.MINUTES).build()
    }
}
