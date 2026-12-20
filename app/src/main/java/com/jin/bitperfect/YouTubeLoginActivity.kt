package com.jin.bitperfect

import android.annotation.SuppressLint
import android.content.DialogInterface
import android.graphics.Color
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
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Minimal WebView login screen used to obtain YouTube/Google cookies.
 *
 * Google sometimes refuses embedded-WebView sign-in ("This browser or app may
 * not be secure"). The screen therefore also offers manual cookie paste and
 * always exposes a "save cookies" button. Nothing is saved until we actually
 * see an authenticated cookie or the user presses save.
 *
 * After saving, the cookie is checked against the YouTube Music account:
 * account name / @handle / email are shown, and invalid or expired cookies
 * produce an explicit warning. No account request is made while logged out.
 */
class YouTubeLoginActivity : AppCompatActivity() {
    private lateinit var webView: WebView
    private lateinit var statusView: TextView
    private val cookieJar = LinkedHashMap<String, String>()
    private var autoSaved = false
    private var statusLocked = false
    private var capturedPageId: String? = null
    private var capturedAuthUser: String? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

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
                if (host.endsWith("youtube.com") || host.endsWith("google.com") || host.endsWith("googlevideo.com")) {
                    val header = request?.requestHeaders?.entries
                        ?.firstOrNull { it.key.equals("Cookie", ignoreCase = true) }
                        ?.value
                    captureCookies(header)
                }
                return null
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                captureCookies(CookieManager.getInstance().getCookie(url ?: ""))
                captureCookies(CookieManager.getInstance().getCookie("https://www.youtube.com"))
                captureCookies(CookieManager.getInstance().getCookie("https://accounts.google.com"))
                val onYouTube = url?.let { runCatching { android.net.Uri.parse(it).host }.getOrNull() }
                    ?.endsWith("youtube.com") == true
                if (onYouTube && hasSapisidCookie() && !autoSaved) {
                    captureSessionOptionsThenSave()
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
            setOnClickListener { saveCookies(auto = false) }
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
            verifySavedAccount(closeOnSuccess = false)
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

    private fun hasAuthCookie(): Boolean = synchronized(cookieJar) {
        listOf(
            "SAPISID", "__Secure-3PAPISID", "__Secure-3PSID", "__Secure-1PSID",
            "SID", "HSID", "SSID"
        ).any { cookieJar.containsKey(it) }
    }

    /** Auth-cookie check used for automatic saving on YouTube pages. */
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
     * Read the brand-account page id and session index that YouTube's web
     * client uses (X-Goog-PageId / X-Goog-AuthUser). Falls back to defaults
     * when the page has no ytcfg, then saves the captured cookies once.
     */
    private fun captureSessionOptionsThenSave() {
        if (autoSaved) return
        autoSaved = true
        val script = "(function(){try{var c=window.ytcfg;if(!c||!c.get)return '';" +
            "var p=c.get('DELEGATED_SESSION_ID');var a=c.get('SESSION_INDEX');" +
            "return (p==null?'':String(p))+'|'+(a==null?'':String(a));}catch(e){return '';}})()"
        webView.evaluateJavascript(script) { raw ->
            runCatching {
                val decoded = org.json.JSONTokener(raw ?: "null").nextValue() as? String ?: ""
                val parts = decoded.split('|', limit = 2)
                capturedPageId = parts.getOrNull(0)?.trim()?.takeIf { it.matches(Regex("^[0-9]{1,32}$")) }
                capturedAuthUser = parts.getOrNull(1)?.trim()?.takeIf { it.matches(Regex("^[0-9]{1,3}$")) }
            }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                saveCookies(auto = true)
            }
        }
    }

    private fun saveCookies(auto: Boolean) {
        val value = synchronized(cookieJar) {
            cookieJar.entries.joinToString("; ") { "${it.key}=${it.value}" }
        }
        val count = synchronized(cookieJar) { cookieJar.size }
        if (value.isBlank()) {
            if (!auto) Toast.makeText(this, getString(R.string.youtube_cookie_empty), Toast.LENGTH_LONG).show()
            return
        }
        statusLocked = true
        try {
            if (auto) {
                YtStreamHelper.setAccountSessionOptions(this, capturedPageId, capturedAuthUser)
            }
            YtStreamHelper.setCookies(this, value)
            val message = getString(R.string.youtube_cookie_saved) + " (" + count + ")"
            if (!auto) Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
            verifySavedAccount(closeOnSuccess = !auto)
        } catch (t: Throwable) {
            statusLocked = false
            Toast.makeText(this, t.message ?: getString(R.string.youtube_cookie_empty), Toast.LENGTH_LONG).show()
        }
    }

    /** Verify the stored cookie against YouTube Music; never request when logged out. */
    private fun verifySavedAccount(closeOnSuccess: Boolean) {
        statusLocked = true
        if (!YtStreamHelper.hasCookies()) {
            statusView.text = getString(R.string.youtube_login_status_logged_out)
            mainHandlerNotify(false, null, null)
            return
        }
        if (!YtStreamHelper.hasAccountSession()) {
            val warning = getString(R.string.youtube_login_status_invalid)
            showInvalidCookie(warning)
            mainHandlerNotify(false, null, warning)
            return
        }
        statusView.text = getString(R.string.youtube_login_status_checking)
        scope.launch {
            val result = withContext(Dispatchers.IO) { YouTube.accountInfo() }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                result.fold(
                    onSuccess = { account ->
                        statusView.text = getString(
                            R.string.youtube_login_status_verified,
                            formatAccount(account),
                        )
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
                    onFailure = { error ->
                        val message = error.message?.takeIf { it.isNotBlank() }
                        val warning = getString(R.string.youtube_login_status_invalid) +
                            if (message != null) " ($message)" else ""
                        showInvalidCookie(warning)
                        mainHandlerNotify(false, null, warning)
                    }
                )
            }
        }
    }

    private fun mainHandlerNotify(loggedIn: Boolean, account: AccountInfo?, warning: String?) {
        runCatching { USSBAPPlayerBridge.get(applicationContext).notifyAccountStatus(loggedIn, account, warning) }
    }

    private fun showInvalidCookie(message: String) {
        statusView.text = message
        Toast.makeText(this, getString(R.string.youtube_login_status_invalid), Toast.LENGTH_LONG).show()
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
                try {
                    val parsed = CookieImport.parse(raw)
                    YtStreamHelper.setAccountSessionOptions(
                        this,
                        pageIdInput.text?.toString()?.trim(),
                        authUserInput.text?.toString()?.trim(),
                    )
                    YtStreamHelper.setCookies(this, parsed.cookieHeader)
                    val expired = if (parsed.expiredSkipped > 0) {
                        getString(R.string.youtube_login_paste_expired_skipped, parsed.expiredSkipped)
                    } else ""
                    Toast.makeText(
                        this,
                        getString(R.string.youtube_login_paste_saved, parsed.cookies.size) + expired,
                        Toast.LENGTH_SHORT
                    ).show()
                    verifySavedAccount(closeOnSuccess = true)
                } catch (e: CookieImport.CookieImportException) {
                    Toast.makeText(this, e.message ?: getString(R.string.youtube_login_status_invalid), Toast.LENGTH_LONG).show()
                } catch (t: Throwable) {
                    Toast.makeText(this, t.message ?: getString(R.string.youtube_cookie_empty), Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    override fun onDestroy() {
        scope.cancel()
        try {
            webView.stopLoading()
            webView.destroy()
        } catch (_: Throwable) {}
        super.onDestroy()
    }
}
