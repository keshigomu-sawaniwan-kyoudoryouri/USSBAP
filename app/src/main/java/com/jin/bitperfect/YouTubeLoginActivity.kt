package com.jin.bitperfect

import android.annotation.SuppressLint
import android.content.DialogInterface
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.util.TypedValue
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.jin.bitperfect.innertube.YouTube
import com.jin.bitperfect.innertube.models.AccountInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.json.JSONTokener
import java.util.concurrent.Executors

/**
 * Minimal WebView login screen used to obtain YouTube/Google cookies.
 *
 * Google sometimes refuses embedded-WebView sign-in ("This browser or app may
 * not be secure"). The screen therefore also offers manual cookie paste and
 * always exposes a "save cookies" button.
 *
 * Only youtube.com cookies are collected (google.com sign-in cookies such as
 * accounts.google.com SAPISID must not be mixed into the YouTube cookie
 * header). A WebView cookie is saved automatically only after it has been
 * verified against the YouTube Music account; unauthenticated cookies are
 * never persisted. The manual paste dialog supports raw Cookie headers,
 * Cookie-Editor / EditThisCookie JSON and Netscape cookies.txt.
 */
class YouTubeLoginActivity : AppCompatActivity() {
    private lateinit var webView: WebView
    private lateinit var statusView: TextView
    private val cookieJar = LinkedHashMap<String, String>()
    private var autoSaved = false
    private var statusLocked = false
    private var storedCookieVerified = false
    private var lastAutoCandidate = ""
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val verifyExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "YTAccountVerify").apply { isDaemon = true }
    }
    private val verifyDispatcher = verifyExecutor.asCoroutineDispatcher()

    private val loginUrl =
        "https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fwww.youtube.com%2F"

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CookieManager.getInstance().setAcceptCookie(true)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(getColor(R.color.app_bg))
        }
        statusView = TextView(this).apply {
            text = getString(R.string.youtube_login_hint)
            setTextColor(getColor(R.color.accent))
            textSize = 12f
            setPadding(28, 20, 28, 12)
        }
        root.addView(statusView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        webView = WebView(this)
        webView.setBackgroundColor(Color.BLACK)
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            @Suppress("DEPRECATION")
            databaseEnabled = true
            loadWithOverviewMode = true
            useWideViewPort = true
            builtInZoomControls = true
            displayZoomControls = false
            allowFileAccess = false
            allowContentAccess = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            // A desktop Chrome UA gives the embedded login flow a better chance
            // of being accepted; Google still blocks some WebViews, in which
            // case the manual cookie paste path remains available.
            userAgentString =
                "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)
        webView.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                val host = request?.url?.host.orEmpty()
                // Keep google.com cookies out: accounts.google.com also sets
                // SAPISID-like cookies for signed-out login flow sessions.
                if (isYouTubeHost(host)) {
                    val header = request?.requestHeaders?.entries
                        ?.firstOrNull { it.key.equals("Cookie", ignoreCase = true) }
                        ?.value
                    captureCookies(header)
                }
                return null
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                val host = url?.let { runCatching { Uri.parse(it).host }.getOrNull() }.orEmpty()
                if (isYouTubeHost(host)) {
                    captureCookies(CookieManager.getInstance().getCookie(url ?: ""))
                    refreshYouTubeCookies()
                    if (hasSapisidCookie() && !autoSaved) {
                        maybeAutoVerify()
                    }
                }
            }
        }
        root.addView(webView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            0,
            1f
        ))

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(20, 14, 20, 28)
        }
        val save = Button(this).apply {
            text = getString(R.string.youtube_login_save)
            setOnClickListener { saveCookiesFromWebView() }
        }
        val manual = Button(this).apply {
            text = getString(R.string.youtube_login_manual)
            setOnClickListener { showManualCookieDialog() }
        }
        val close = Button(this).apply {
            text = getString(R.string.youtube_login_close)
            setOnClickListener { finish() }
        }
        bar.addView(save, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        bar.addView(manual, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        bar.addView(close, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(bar, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        setContentView(root)
        webView.loadUrl(loginUrl)

        // Existing stored cookies: show the account check result without
        // sending any request if no usable auth cookie is present.
        if (YtStreamHelper.hasCookies()) {
            verifySavedAccount()
        } else {
            statusView.text = getString(R.string.youtube_login_status_logged_out)
            mainHandlerNotify(false, null, null)
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (webView.canGoBack()) webView.goBack() else finish()
            }
        })
    }

    private fun isYouTubeHost(host: String): Boolean =
        host == "youtube.com" || host.endsWith(".youtube.com")

    private fun captureCookies(raw: String?) {
        if (raw.isNullOrBlank()) return
        var changed = false
        synchronized(cookieJar) {
            for (pair in raw.split(';')) {
                val index = pair.indexOf('=')
                if (index <= 0) continue
                val name = pair.substring(0, index).trim()
                val value = pair.substring(index + 1).trim()
                if (name.isEmpty() || value.isEmpty()) continue
                if (cookieJar[name] != value) {
                    cookieJar[name] = value
                    changed = true
                }
            }
        }
        if (changed) runOnUiThread { updateStatus() }
    }

    private fun refreshYouTubeCookies() {
        val manager = CookieManager.getInstance()
        captureCookies(manager.getCookie("https://www.youtube.com/"))
        captureCookies(manager.getCookie("https://music.youtube.com/"))
        val current = webView.url
        if (current != null) {
            val host = runCatching { Uri.parse(current).host }.getOrNull().orEmpty()
            if (isYouTubeHost(host)) captureCookies(manager.getCookie(current))
        }
    }

    private fun currentCookieHeader(): String = synchronized(cookieJar) {
        cookieJar.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    private fun hasAuthCookie(): Boolean = synchronized(cookieJar) {
        listOf(
            "SAPISID", "__Secure-3PAPISID", "__Secure-3PSID", "__Secure-1PSID",
            "SID", "HSID", "SSID"
        ).any { cookieJar.containsKey(it) }
    }

    /** Auth-cookie check used for automatic verification on YouTube pages. */
    private fun hasSapisidCookie(): Boolean = synchronized(cookieJar) {
        !cookieJar["SAPISID"].isNullOrBlank() || !cookieJar["__Secure-3PAPISID"].isNullOrBlank()
    }

    private fun updateStatus() {
        if (isFinishing || statusLocked) return
        val count = synchronized(cookieJar) { cookieJar.size }
        val authenticated = hasAuthCookie()
        statusView.text = if (authenticated) {
            getString(R.string.youtube_login_status_logged_in) + " ($count)"
        } else {
            getString(R.string.youtube_login_hint) + " ($count)"
        }
    }

    /**
     * Run account verification with a candidate cookie on the dedicated
     * verifier thread, restoring the persisted InnerTube session afterward.
     * The candidate is only written to storage by the caller after success.
     */
    private suspend fun verifyTemporary(cookie: String, pageId: String?, authUser: String?): Result<AccountInfo> {
        return try {
            YouTube.setAccountSession(cookie, pageId, authUser)
            val result = YouTube.accountInfo()
            result
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            YtStreamHelper.syncInnerTubeSession()
        }
    }

    /** Validate the candidate and persist it only when YouTube Music confirms the account. */
    private fun verifyAndPersist(
        cookie: String,
        pageId: String?,
        authUser: String?,
        closeOnSuccess: Boolean,
        onFailure: (Throwable) -> Unit,
    ) {
        scope.launch(verifyDispatcher) {
            val result = verifyTemporary(cookie, pageId, authUser)
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                result.fold(
                    onSuccess = { account ->
                        YtStreamHelper.setAccountSessionOptions(this@YouTubeLoginActivity, pageId, authUser)
                        YtStreamHelper.setCookies(this@YouTubeLoginActivity, cookie)
                        autoSaved = true
                        statusLocked = true
                        storedCookieVerified = true
                        statusView.text = getString(R.string.youtube_login_status_verified, formatAccount(account))
                        mainHandlerNotify(true, account, null)
                        if (closeOnSuccess) {
                            Toast.makeText(
                                this@YouTubeLoginActivity,
                                getString(R.string.youtube_login_verified_toast, formatAccount(account)),
                                Toast.LENGTH_SHORT
                            ).show()
                            finish()
                        }
                    },
                    onFailure = { error -> onFailure(error) },
                )
            }
        }
    }

    private fun invalidWarning(error: Throwable?): String {
        val detail = error?.message?.takeIf { it.isNotBlank() }
        return getString(R.string.youtube_login_status_invalid) +
            if (detail != null) " ($detail)" else ""
    }

    /** Read the stored cookie's account info; never request without an auth cookie. */
    private fun verifySavedAccount() {
        statusLocked = true
        if (!YtStreamHelper.hasCookies()) {
            statusView.text = getString(R.string.youtube_login_status_logged_out)
            mainHandlerNotify(false, null, null)
            return
        }
        val cookie = YtStreamHelper.cookies
        val pageId = YtStreamHelper.delegatedPageId.ifEmpty { null }
        val authUser = YtStreamHelper.authUser
        if (!YtStreamHelper.hasAccountSession()) {
            val warning = getString(R.string.youtube_login_status_invalid)
            showInvalidCookie(warning, toast = false)
            mainHandlerNotify(false, null, warning)
            return
        }
        statusView.text = getString(R.string.youtube_login_status_checking)
        scope.launch(verifyDispatcher) {
            val result = verifyTemporary(cookie, pageId, authUser)
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                result.fold(
                    onSuccess = { account ->
                        storedCookieVerified = true
                        statusView.text = getString(R.string.youtube_login_status_verified, formatAccount(account))
                        mainHandlerNotify(true, account, null)
                    },
                    onFailure = { error ->
                        val warning = invalidWarning(error)
                        showInvalidCookie(warning, toast = false)
                        mainHandlerNotify(false, null, warning)
                    },
                )
            }
        }
    }

    /**
     * After the WebView reaches a YouTube page, verify a newly changed auth
     * cookie before saving it. Unsigned/blocked login pages are left alone.
     */
    private fun maybeAutoVerify() {
        val candidate = currentCookieHeader()
        if (candidate.isBlank() || !hasSapisidCookie() || autoSaved) return
        if (candidate == YtStreamHelper.cookies) {
            // This exact cookie was already checked when the screen opened.
            if (storedCookieVerified) autoSaved = true
            return
        }
        if (candidate == lastAutoCandidate) return
        lastAutoCandidate = candidate
        captureSessionOptions { pageId, authUser ->
            if (isFinishing || isDestroyed) return@captureSessionOptions
            if (candidate != currentCookieHeader()) {
                lastAutoCandidate = ""
                runCatching { maybeAutoVerify() }
                return@captureSessionOptions
            }
            if (!statusLocked) statusView.text = getString(R.string.youtube_login_status_checking)
            verifyAndPersist(candidate, pageId, authUser, closeOnSuccess = false) { _ ->
                // Do not save an unverified WebView cookie and do not show a
                // scary "expired" warning while the user is still on Google's
                // sign-in pages; wait for a real login cookie instead.
                if (!storedCookieVerified && !statusLocked) {
                    statusView.text = getString(R.string.youtube_login_hint)
                }
            }
        }
    }

    /**
     * Read brand-account page id / session index from the YouTube page's
     * ytcfg (X-Goog-PageId / X-Goog-AuthUser). Calls back with nulls when the
     * current page is not a YouTube page or has no ytcfg.
     */
    private fun captureSessionOptions(callback: (String?, String?) -> Unit) {
        val current = webView.url
        val host = current?.let { runCatching { Uri.parse(it).host }.getOrNull() }.orEmpty()
        if (!isYouTubeHost(host)) {
            callback(null, null)
            return
        }
        val script = "(function(){try{var c=window.ytcfg;if(!c||!c.get)return '';" +
            "var p=c.get('DELEGATED_SESSION_ID');var a=c.get('SESSION_INDEX');" +
            "return (p==null?'':String(p))+'|'+(a==null?'':String(a));}catch(e){return '';}})()"
        webView.evaluateJavascript(script) { raw ->
            var pageId: String? = null
            var authUser: String? = null
            runCatching {
                val decoded = JSONTokener(raw ?: "null").nextValue() as? String ?: ""
                val parts = decoded.split('|', limit = 2)
                pageId = parts.getOrNull(0)?.trim()?.takeIf { it.matches(Regex("^[0-9]{1,32}$")) }
                authUser = parts.getOrNull(1)?.trim()?.takeIf { it.matches(Regex("^[0-9]{1,3}$")) }
            }
            runOnUiThread {
                if (!isFinishing && !isDestroyed) callback(pageId, authUser)
            }
        }
    }

    /** Explicit save button for the current WebView's YouTube cookies. */
    private fun saveCookiesFromWebView() {
        refreshYouTubeCookies()
        val candidate = currentCookieHeader()
        if (candidate.isBlank() || !hasSapisidCookie()) {
            Toast.makeText(this, getString(R.string.youtube_cookie_empty), Toast.LENGTH_LONG).show()
            return
        }
        statusLocked = true
        statusView.text = getString(R.string.youtube_login_status_checking)
        captureSessionOptions { pageId, authUser ->
            if (isFinishing || isDestroyed) return@captureSessionOptions
            verifyAndPersist(candidate, pageId, authUser, closeOnSuccess = true) { error ->
                showInvalidCookie(invalidWarning(error))
            }
        }
    }

    private fun showInvalidCookie(message: String, toast: Boolean = true) {
        statusLocked = true
        statusView.text = message
        if (toast) Toast.makeText(this, getString(R.string.youtube_login_status_invalid), Toast.LENGTH_LONG).show()
    }

    private fun mainHandlerNotify(loggedIn: Boolean, account: AccountInfo?, warning: String?) {
        runCatching { USSBAPPlayerBridge.get(applicationContext).notifyAccountStatus(loggedIn, account, warning) }
    }

    private fun formatAccount(account: AccountInfo): String {
        val parts = mutableListOf<String>()
        account.name.takeIf { it.isNotBlank() }?.let { parts.add(it) }
        account.channelHandle?.takeIf { it.isNotBlank() }?.let {
            parts.add(if (it.startsWith("@")) it else "@$it")
        }
        account.email?.takeIf { it.isNotBlank() }?.let { parts.add(it) }
        return parts.joinToString(" · ")
    }

    private fun showManualCookieDialog() {
        val padding = (18 * resources.displayMetrics.density).toInt()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padding, padding / 2, padding, 0)
        }
        val input = EditText(this).apply {
            hint = getString(R.string.youtube_login_paste_cookie_hint)
            setText(YtStreamHelper.cookies)
            setSingleLine(false)
            minLines = 4
            maxLines = 8
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        }
        val pageIdInput = EditText(this).apply {
            hint = getString(R.string.youtube_login_paste_page_id_hint)
            setText(YtStreamHelper.delegatedPageId)
            setSingleLine(true)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        }
        val authUserInput = EditText(this).apply {
            hint = getString(R.string.youtube_login_paste_auth_user_hint)
            setText(YtStreamHelper.authUser.ifBlank { "0" })
            setSingleLine(true)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        }
        container.addView(input, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        container.addView(pageIdInput, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        container.addView(authUserInput, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        val scroll = ScrollView(this).apply { addView(container) }

        AlertDialog.Builder(this)
            .setTitle(getString(R.string.youtube_login_paste_title))
            .setView(scroll)
            .setPositiveButton(getString(R.string.youtube_login_paste_action)) { _: DialogInterface, _: Int ->
                val raw = input.text?.toString()?.trim().orEmpty()
                if (raw.isEmpty()) {
                    Toast.makeText(this, getString(R.string.youtube_cookie_empty), Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val parsed = try {
                    CookieImport.parse(raw)
                } catch (e: CookieImport.CookieImportException) {
                    Toast.makeText(this, e.message ?: getString(R.string.youtube_login_status_invalid), Toast.LENGTH_LONG).show()
                    return@setPositiveButton
                }
                val pageId = pageIdInput.text?.toString()?.trim()
                    ?.takeIf { it.matches(Regex("^[0-9]{1,32}$")) }
                val authUser = authUserInput.text?.toString()?.trim()
                    ?.takeIf { it.matches(Regex("^[0-9]{1,3}$")) }
                statusLocked = true
                statusView.text = getString(R.string.youtube_login_status_checking)
                verifyAndPersist(parsed.cookieHeader, pageId, authUser, closeOnSuccess = true) { error ->
                    val expired = if (parsed.expiredSkipped > 0) {
                        getString(R.string.youtube_login_paste_expired_skipped, parsed.expiredSkipped)
                    } else ""
                    showInvalidCookie(invalidWarning(error) + expired)
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    override fun onDestroy() {
        scope.cancel()
        runCatching { verifyDispatcher.close() }
        verifyExecutor.shutdownNow()
        try {
            webView.stopLoading()
            webView.destroy()
        } catch (_: Throwable) {}
        super.onDestroy()
    }
}
