package app.eyemail.authentication.indo

import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import app.eyemail.Ey
import app.eyemail.authentication.PageHeader

/**
 * The Indo Account sign in, inside the app.
 *
 * Signing in happens on their own page, so the password is never typed into a screen we
 * draw. The page is loaded here rather than in a browser, so the person never leaves the
 * app, and the one time code it hands back is caught before the page is allowed to load.
 */
object IndoSignIn {
    const val BASE = "https://indoaccount.indoworkspace.in/frontend"
    const val RETURN_BASE = "https://eyemail.indoworkspace.in/personal/mail/"

    /** The sign in address for one side: personal or business. */
    fun loginUrl(kind: String): String = pageUrl("login", kind)

    /** The same for the other two pages: creating an account and getting a password back. */
    fun pageUrl(page: String, kind: String = "personal"): String {
        val side = if (kind == "business") "business" else "personal"
        val step = when (page) {
            "signup" -> "signup"
            "forgot" -> "forgot"
            else -> "login"
        }
        // Exactly the address the web page uses. A query on it made the Indo Account page
        // refuse the next and send the person to its management panel instead.
        val next = Uri.encode(RETURN_BASE)
        return "$BASE/$step/?next=$next&kind=$side&handoff_app=EYEMAIL"
    }

    /** The one time code in the address the page comes back to, or null while it is still elsewhere. */
    fun codeOf(address: String): String? {
        if (!address.startsWith(RETURN_BASE)) return null
        return runCatching { Uri.parse(address).getQueryParameter("code") }.getOrNull()
            ?.takeIf { it.isNotBlank() }
    }
}

@Composable
fun IndoSignInPage(
    kind: String,
    onCode: (String) -> Unit,
    onBack: () -> Unit,
    page: String = "login",
) {
    Column(
        modifier = Modifier.fillMaxSize().background(Ey.Bg).statusBarsPadding(),
    ) {
        PageHeader(
            title = when (page) {
                "signup" -> "Create your Indo Account"
                "forgot" -> "Reset your password"
                else -> if (kind == "business") "Business mail sign in" else "Personal mail sign in"
            },
            onBack = onBack,
        )
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                WebView(context).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: android.webkit.WebResourceRequest?,
                        ): Boolean {
                            val target = request?.url?.toString().orEmpty()
                            val code = IndoSignIn.codeOf(target)
                            if (code != null) {
                                onCode(code)
                                return true
                            }
                            // Stay on the sign in pages. Anything else opens nowhere, rather
                            // than loading an unknown page inside the app.
                            return !(target.startsWith(IndoSignIn.BASE) ||
                                target.startsWith(IndoSignIn.RETURN_BASE))
                        }
                    }
                    loadUrl(IndoSignIn.pageUrl(page, kind))
                }
            },
        )
    }
}
