package app.eyemail.authentication

import app.eyemail.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Every call the three auth screens make, in one place.
 *
 * The endpoints are the same ones the web app calls, with the same bodies, so a
 * change on the server never needs a second implementation here.
 */
object EyemailAuthService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val JSON = "application/json; charset=utf-8".toMediaType()

    class ApiError(message: String) : Exception(message)

    data class Session(
        val uid: String,
        val email: String,
        val idToken: String,
        val refreshToken: String = "",
        val expiresInSeconds: Long = 3600,
    )

    private suspend fun post(
        path: String,
        body: JSONObject,
        idToken: String? = null,
        absolute: Boolean = false,
    ): JSONObject = withContext(Dispatchers.IO) {
        val url = if (absolute) path else "${BuildConfig.BACKEND_URL}$path"
        val builder = Request.Builder()
            .url(url)
            .post(body.toString().toRequestBody(JSON))
            .header("Content-Type", "application/json")
        if (idToken != null) builder.header("Authorization", "Bearer $idToken")

        client.newCall(builder.build()).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            val json = if (raw.isBlank()) JSONObject() else runCatching { JSONObject(raw) }.getOrElse { JSONObject() }
            if (!response.isSuccessful) {
                val detail = readError(json)
                // Configuration failures are hard to tell apart on a phone, so the
                // message carries the facts: the code, and how long the key is.
                val hint = if (detail.contains("unregistered callers") || detail.contains("API key")) {
                    " (HTTP ${response.code}, key length ${BuildConfig.FIREBASE_API_KEY.trim().length})"
                } else {
                    ""
                }
                throw ApiError(friendly(detail) + hint)
            }
            json
        }
    }

    /** Reads the message out of either shape: {"detail":"..."} or {"error":{"message":"..."}}. */
    private fun readError(json: JSONObject): String {
        json.optString("detail").takeIf { it.isNotBlank() }?.let { return it }
        val nested = json.optJSONObject("error")
        if (nested != null) {
            nested.optString("message").takeIf { it.isNotBlank() }?.let { return it }
            return "Something went wrong."
        }
        return json.optString("error").ifBlank { "Something went wrong." }
    }

    /** The server speaks in sentences already; this only softens the raw Firebase codes. */
    private fun friendly(detail: String): String = when {
        detail.contains("EMAIL_EXISTS") -> "That address is already taken."
        detail.contains("WEAK_PASSWORD") -> "That password is too short. Use at least 6 characters."
        detail.contains("EMAIL_NOT_FOUND") -> "No account with that address."
        detail.contains("INVALID_PASSWORD") -> "That password is not right."
        detail.contains("TOO_MANY_ATTEMPTS_TRY_LATER") -> "Too many tries. Wait a minute and try again."
        detail.contains("INVALID_LOGIN_CREDENTIALS") -> "That address or password is not right."
        detail.contains("INVALID_EMAIL") -> "That address does not look right."
        detail.contains("unregistered callers") ->
            "This build is not allowed to talk to Firebase. The FIREBASE_API_KEY secret is missing or wrong."
        detail.contains("API key not valid") || detail.contains("API_KEY_INVALID") ->
            "The Firebase key in this build is not valid. Check the FIREBASE_API_KEY secret."
        detail.contains("PERMISSION_DENIED") || detail.contains("API has not been used") ->
            "Firebase refused the call. The Identity Toolkit API may be off for this project."
        detail.contains("service account") || detail.contains("Could not load the default credentials") ->
            "The server has no Firebase credentials. Check FIREBASE_SERVICE_ACCOUNT_JSON on Render."
        else -> detail
    }

    /**
     * Trade the one time code the Indo Account sign in hands back for our own session.
     *
     * The session name is what every call carries from here on. It does not expire on the
     * phone: the server replaces the token behind it when it runs out, so there is nothing
     * to renew here and no Firebase login involved.
     */
    suspend fun exchangeIndoCode(code: String, kind: String): Session = withContext(Dispatchers.IO) {
        val body = JSONObject().put("code", code).put("kind", kind)
        val request = Request.Builder()
            .url("${BuildConfig.BACKEND_URL}/api/auth/indo-exchange")
            .post(body.toString().toRequestBody(JSON))
            .header("Content-Type", "application/json")
            .build()
        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            val json = if (raw.isBlank()) JSONObject() else runCatching { JSONObject(raw) }.getOrElse { JSONObject() }
            if (!response.isSuccessful) {
                val detail = readError(json)
                throw ApiError(
                    if (detail.isNotBlank()) detail
                    else "The sign in could not be finished (HTTP ${response.code}). Try again."
                )
            }
            val address = json.optString("address").trim().lowercase()
            val session = json.optString("token").trim()
            if (address.isBlank() || session.isBlank()) {
                throw ApiError("The sign in did not come back complete. Try again in a moment.")
            }
            Session(
                uid = address,
                email = address,
                idToken = session,
                refreshToken = "",
                // The session name itself does not run out on the phone, so nothing here
                // should try to renew it. Thirty days is the server's own window.
                expiresInSeconds = 30L * 24L * 3600L,
            )
        }
    }
}
