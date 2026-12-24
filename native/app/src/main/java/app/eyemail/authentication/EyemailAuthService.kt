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
 * The one call the auth screens make: trading the code from the Indo Account page for a
 * session of our own.
 *
 * It is the same endpoint and the same body the web app uses, so a change on the server
 * never needs a second implementation here.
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
