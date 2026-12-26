package app.eyemail.home

import app.eyemail.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** One mail, as the app needs it. */
data class Mail(
    val id: String,
    val from: String,
    val fromName: String,
    val to: String,
    val subject: String,
    val snippet: String,
    val body: String,
    val folder: String,
    val read: Boolean,
    val starred: Boolean,
    val createdAt: String,
    val labels: List<String>,
    val cc: String = "",
    val attachments: List<Attachment> = emptyList(),
)

/** One file on a mail. The bytes sit in R2; this is the handle the mail carries. */
data class Attachment(
    val key: String = "",
    val name: String = "",
    val size: Long = 0,
    val type: String = "application/octet-stream",
)

/**
 * Every mailbox call the app makes, in one place.
 *
 * It used to read and write Firestore directly with a Firebase session. With the Indo
 * Account sign in there is no such session, so the same work is asked of the backend,
 * which holds the mailbox and answers for the caller's own mail only.
 */
object MailRepository {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val JSON = "application/json; charset=utf-8".toMediaType()

    class ApiError(message: String) : Exception(message)

    /** ISO 8601 in UTC, made with the classes API 24 has, not java.time. */
    /** The sentence a failed call sent back, in either shape the server uses. */
    private fun readError(raw: String): String = runCatching {
        val json = JSONObject(raw)
        json.optString("detail").takeIf { it.isNotBlank() }
            ?: json.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
            ?: "Could not reach the mailbox."
    }.getOrNull() ?: "Could not reach the mailbox."

    private fun isoNow(): String {
        val pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'"
        val format = java.text.SimpleDateFormat(pattern, java.util.Locale.US)
        format.timeZone = java.util.TimeZone.getTimeZone("UTC")
        return format.format(java.util.Date())
    }


    /** One folder, newest first. */
    suspend fun list(token: String, folder: String, pageSize: Int = 50): List<Mail> =
        fetchFolder(token, folder, pageSize)

    /** Starred is its own list, because the panel has a Starred row. */
    suspend fun listStarred(token: String, pageSize: Int = 50): List<Mail> =
        fetchFolder(token, "starred", pageSize)

    /**
     * One folder, newest first, asked of the server.
     *
     * The app used to read Firestore itself with a Firebase session. With the Indo Account
     * sign in there is no such session, so the same read is asked of the backend, which
     * holds the mailbox and answers for the caller's own mail only.
     */
    private suspend fun fetchFolder(token: String, folder: String, pageSize: Int): List<Mail> =
        withContext(Dispatchers.IO) {
            // The server names this parameter limit_count; limit was silently ignored and
            // every page came back at the default fifty.
            val url = "${BuildConfig.BACKEND_URL}/api/messages?folder=$folder&limit_count=$pageSize"
            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $token")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    if (response.code == 401) app.eyemail.authentication.SessionExpired.announce()
                    throw ApiError(readError(text))
                }
                val json = runCatching { JSONObject(text) }.getOrElse { JSONObject() }
                val rows = json.optJSONArray("messages") ?: JSONArray()
                val out = mutableListOf<Mail>()
                for (i in 0 until rows.length()) {
                    val item = rows.optJSONObject(i) ?: continue
                    out.add(toMail(item))
                }
                out.sortedByDescending { it.createdAt }
            }
        }

    /** One row of the server's answer, in the shape the screens already use. */
    private fun toMail(item: JSONObject): Mail = Mail(
        id = item.optString("id"),
        from = item.optString("from"),
        fromName = item.optString("fromName"),
        to = item.optString("to"),
        subject = item.optString("subject"),
        snippet = item.optString("snippet"),
        body = item.optString("body"),
        folder = item.optString("folder"),
        read = item.optBoolean("read", false),
        starred = item.optBoolean("starred", false),
        createdAt = item.optString("createdAt"),
        labels = runCatching {
            val arr = item.optJSONArray("labels") ?: JSONArray()
            (0 until arr.length()).map { arr.optString(it) }
        }.getOrDefault(emptyList()),
        cc = item.optString("cc"),
        attachments = runCatching {
            val arr = item.optJSONArray("attachments") ?: JSONArray()
            (0 until arr.length()).mapNotNull { i ->
                val f = arr.optJSONObject(i) ?: return@mapNotNull null
                Attachment(
                    key = f.optString("key"),
                    name = f.optString("name"),
                    size = f.optLong("size", 0),
                    type = f.optString("type").ifBlank { "application/octet-stream" },
                )
            }
        }.getOrDefault(emptyList()),
    )

    /** One small change to one mail, done by the server that owns the mailbox. */
    private suspend fun patchMail(token: String, mailId: String, patch: JSONObject) {
        withContext(Dispatchers.IO) {
            val body = JSONObject().put("id", mailId).put("patch", patch)
            val request = Request.Builder()
                .url("${BuildConfig.BACKEND_URL}/api/messages/update")
                .header("Authorization", "Bearer $token")
                .post(body.toString().toRequestBody(JSON))
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    if (response.code == 401) app.eyemail.authentication.SessionExpired.announce()
                    throw ApiError(readError(response.body?.string().orEmpty()))
                }
            }
        }
    }

    suspend fun setRead(token: String, mailId: String, read: Boolean) {
        patchMail(token, mailId, JSONObject().put("read", read))
    }

    suspend fun setStarred(token: String, mailId: String, starred: Boolean) {
        patchMail(token, mailId, JSONObject().put("starred", starred))
    }

    suspend fun setLabels(token: String, mailId: String, labels: List<String>) {
        patchMail(token, mailId, JSONObject().put("labels", JSONArray(labels)))
    }

    suspend fun moveTo(token: String, mailId: String, folder: String) {
        val patch = JSONObject().put("folder", folder)
        if (folder == "trash") patch.put("trashedAt", isoNow())
        patchMail(token, mailId, patch)
    }

    suspend fun deleteForever(token: String, mailId: String) {
        withContext(Dispatchers.IO) {
            val body = JSONObject().put("ids", JSONArray().put(mailId))
            val request = Request.Builder()
                .url("${BuildConfig.BACKEND_URL}/api/messages/delete")
                .header("Authorization", "Bearer $token")
                .post(body.toString().toRequestBody(JSON))
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    if (response.code == 401) app.eyemail.authentication.SessionExpired.announce()
                    throw ApiError(readError(response.body?.string().orEmpty()))
                }
            }
        }
    }

    /**
     * A draft is a mail in the drafts folder, marked as not sent. The server writes the same
     * document the web writes, so it appears on both sides.
     */
    suspend fun saveDraft(
        token: String,
        to: String,
        subject: String,
        body: String,
        cc: List<String> = emptyList(),
        attachments: List<Attachment> = emptyList(),
    ) {
        withContext(Dispatchers.IO) {
            val files = JSONArray()
            attachments.forEach { f ->
                files.put(JSONObject().put("key", f.key).put("name", f.name).put("size", f.size).put("type", f.type))
            }
            val payload = JSONObject()
                .put("attachments", files)
                .put("to", to)
                .put("subject", subject)
                .put("body", body)
                .put("cc", JSONArray(cc))
            val request = Request.Builder()
                .url("${BuildConfig.BACKEND_URL}/api/messages/draft")
                .header("Authorization", "Bearer $token")
                .post(payload.toString().toRequestBody(JSON))
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    if (response.code == 401) app.eyemail.authentication.SessionExpired.announce()
                    throw ApiError(readError(response.body?.string().orEmpty()))
                }
            }
        }
    }

    /** Upload one file. It goes to R2 and the mail keeps only its handle. */
    suspend fun uploadAttachment(token: String, name: String, bytes: ByteArray, mime: String): Attachment =
        withContext(Dispatchers.IO) {
            val body = okhttp3.MultipartBody.Builder().setType(okhttp3.MultipartBody.FORM)
                .addFormDataPart("file", name, bytes.toRequestBody(mime.toMediaType()))
                .build()
            val request = Request.Builder()
                .url("${BuildConfig.BACKEND_URL}/api/attachments")
                .header("Authorization", "Bearer $token")
                .post(body)
                .build()
            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    if (response.code == 401) app.eyemail.authentication.SessionExpired.announce()
                    val detail = runCatching { JSONObject(raw).optString("detail") }.getOrNull()
                    throw ApiError(detail?.takeIf { it.isNotBlank() } ?: "That file could not be added.")
                }
                val json = runCatching { JSONObject(raw) }.getOrElse { JSONObject() }
                Attachment(
                    key = json.optString("key"),
                    name = json.optString("name"),
                    size = json.optLong("size", 0),
                    type = json.optString("type").ifBlank { "application/octet-stream" },
                )
            }
        }

    /** The file itself, for its owner only. */
    suspend fun downloadAttachment(token: String, key: String): ByteArray =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url("${BuildConfig.BACKEND_URL}/api/attachments/${android.net.Uri.encode(key)}")
                .header("Authorization", "Bearer $token")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw ApiError("That file is not there any more.")
                }
                response.body?.bytes() ?: ByteArray(0)
            }
        }

    /** Send through the backend, the same endpoint the web composer uses. */
    suspend fun send(
        token: String,
        to: String,
        subject: String,
        body: String,
        cc: List<String> = emptyList(),
        bcc: List<String> = emptyList(),
        fromAddress: String = "",
        attachments: List<Attachment> = emptyList(),
    ): Unit =
        withContext(Dispatchers.IO) {
            val files = JSONArray()
            attachments.forEach { f ->
                files.put(JSONObject().put("key", f.key).put("name", f.name).put("size", f.size).put("type", f.type))
            }
            val payload = JSONObject()
                .put("attachments", files)
                .put("to", to)
                .put("subject", subject)
                .put("body", body)
                .put("cc", org.json.JSONArray(cc))
                .put("bcc", org.json.JSONArray(bcc))
                .put("fromAddress", fromAddress)
            val request = Request.Builder()
                .url("${BuildConfig.BACKEND_URL}/api/send-email")
                .header("Authorization", "Bearer $token")
                .post(payload.toString().toRequestBody(JSON))
                .build()
            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val detail = runCatching { JSONObject(raw).optString("detail") }.getOrNull()
                    throw ApiError(detail?.takeIf { it.isNotBlank() } ?: "Could not send the mail.")
                }
            }
        }

    /** The phone's Firebase token, so the server can reach this device when mail lands. */
    suspend fun registerPushToken(token: String, fcmToken: String) {
        withContext(Dispatchers.IO) {
            val body = JSONObject().put("token", fcmToken)
            val request = Request.Builder()
                .url("${BuildConfig.BACKEND_URL}/api/push/fcm-subscribe")
                .header("Authorization", "Bearer $token")
                .post(body.toString().toRequestBody(JSON))
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val raw = response.body?.string().orEmpty()
                    throw ApiError(readError(raw))
                }
            }
        }
    }

    /** Tell the server to stop sending to this phone, for this account. */
    suspend fun fcmUnsubscribe(token: String, fcmToken: String) {
        withContext(Dispatchers.IO) {
            val body = JSONObject().put("token", fcmToken)
            val request = Request.Builder()
                .url("${BuildConfig.BACKEND_URL}/api/push/fcm-unsubscribe")
                .header("Authorization", "Bearer $token")
                .post(body.toString().toRequestBody(JSON))
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw ApiError(readError(response.body?.string().orEmpty()))
                }
            }
        }
    }

    data class PushTestResult(val tokens: Int, val sent: Int, val error: String)

    /** Ask the server to notify this phone, so a silent failure can be named. */
    suspend fun pushTest(token: String): PushTestResult = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("${BuildConfig.BACKEND_URL}/api/push/fcm-test")
            .header("Authorization", "Bearer $token")
            .post(JSONObject().toString().toRequestBody(JSON))
            .build()
        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                if (response.code == 401) app.eyemail.authentication.SessionExpired.announce()
                throw ApiError(readError(raw))
            }
            val body = runCatching { JSONObject(raw) }.getOrDefault(JSONObject())
            PushTestResult(
                tokens = body.optInt("tokens", 0),
                sent = body.optInt("sent", 0),
                error = body.optString("error", ""),
            )
        }
    }

    data class LastPush(
        val at: String,
        val subject: String,
        val sent: Int,
        val error: String,
        val phones: Int,
    )

    /** What the server did the last time real mail arrived for this account. */
    suspend fun lastPushStatus(token: String): LastPush = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("${BuildConfig.BACKEND_URL}/api/push/last-status")
            .header("Authorization", "Bearer $token")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                if (response.code == 401) app.eyemail.authentication.SessionExpired.announce()
                throw ApiError(readError(raw))
            }
            val body = runCatching { JSONObject(raw) }.getOrDefault(JSONObject())
            LastPush(
                at = body.optString("at"),
                subject = body.optString("subject"),
                sent = body.optInt("fcmSent", 0),
                error = body.optString("fcmError"),
                phones = body.optInt("phones", 0),
            )
        }
    }

    /** Empty trash in one call, the same endpoint the web uses. */
    suspend fun emptyTrash(token: String): Int = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("${BuildConfig.BACKEND_URL}/api/messages/empty-trash")
            .header("Authorization", "Bearer $token")
            .post(JSONObject().toString().toRequestBody(JSON))
            .build()
        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                if (response.code == 401) app.eyemail.authentication.SessionExpired.announce()
                throw ApiError(readError(raw))
            }
            runCatching { JSONObject(raw).optInt("deleted", 0) }.getOrDefault(0)
        }
    }

    /** Storage and the free plan limit, from the profile the backend already serves. */
    suspend fun profile(token: String): JSONObject = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("${BuildConfig.BACKEND_URL}/api/user/profile")
            .header("Authorization", "Bearer $token")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                if (response.code == 401) app.eyemail.authentication.SessionExpired.announce()
                throw ApiError(readError(raw))
            }
            JSONObject(raw).optJSONObject("profile") ?: JSONObject()
        }
    }

    /** Every address this account can send from and receive on. */
    suspend fun addresses(token: String): List<Pair<String, String>> = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("${BuildConfig.BACKEND_URL}/api/addresses")
            .header("Authorization", "Bearer $token")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                if (response.code == 401) app.eyemail.authentication.SessionExpired.announce()
                throw ApiError(readError(raw))
            }
            val rows = JSONObject(raw).optJSONArray("addresses") ?: JSONArray()
            (0 until rows.length()).mapNotNull { i ->
                val o = rows.optJSONObject(i) ?: return@mapNotNull null
                val address = o.optString("address", "")
                if (address.isBlank()) null else address to o.optString("kind", "mailbox")
            }
        }
    }

    /** Add an address on a verified domain, or an alias on ours. */
    suspend fun addAddress(token: String, address: String) = withContext(Dispatchers.IO) {
        val body = JSONObject().put("address", address).toString().toRequestBody(JSON)
        val request = Request.Builder()
            .url("${BuildConfig.BACKEND_URL}/api/addresses/add")
            .header("Authorization", "Bearer $token")
            .post(body)
            .build()
        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                if (response.code == 401) app.eyemail.authentication.SessionExpired.announce()
                throw ApiError(readError(raw))
            }
        }
    }

    /** Give one address back. */
    suspend fun removeAddress(token: String, address: String) = withContext(Dispatchers.IO) {
        val body = JSONObject().put("address", address).toString().toRequestBody(JSON)
        val request = Request.Builder()
            .url("${BuildConfig.BACKEND_URL}/api/addresses/remove")
            .header("Authorization", "Bearer $token")
            .post(body)
            .build()
        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                if (response.code == 401) app.eyemail.authentication.SessionExpired.announce()
                throw ApiError(readError(raw))
            }
        }
    }

    /** Every domain this account has added, with its records and its state. */
    suspend fun domains(token: String): List<JSONObject> = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("${BuildConfig.BACKEND_URL}/api/domains")
            .header("Authorization", "Bearer $token")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                if (response.code == 401) app.eyemail.authentication.SessionExpired.announce()
                throw ApiError(readError(raw))
            }
            val rows = JSONObject(raw).optJSONArray("domains") ?: JSONArray()
            (0 until rows.length()).mapNotNull { i -> rows.optJSONObject(i) }
        }
    }

    /** Give a domain back, so it can be added again by anyone, including its owner. */
    suspend fun removeDomain(token: String, domain: String) = withContext(Dispatchers.IO) {
        val body = JSONObject().put("domain", domain).toString().toRequestBody(JSON)
        val request = Request.Builder()
            .url("${BuildConfig.BACKEND_URL}/api/domains/remove")
            .header("Authorization", "Bearer $token")
            .post(body)
            .build()
        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                if (response.code == 401) app.eyemail.authentication.SessionExpired.announce()
                throw ApiError(readError(raw))
            }
        }
    }

    /** Ask the server for the DNS records of a domain, or to check them for real. */
    suspend fun domain(token: String, domain: String, check: Boolean = false): JSONObject =
        withContext(Dispatchers.IO) {
            val path = if (check) "/api/domains/check" else "/api/domains/add"
            val body = JSONObject().put("domain", domain).toString().toRequestBody(JSON)
            val request = Request.Builder()
                .url("${BuildConfig.BACKEND_URL}$path")
                .header("Authorization", "Bearer $token")
                .post(body)
                .build()
            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    if (response.code == 401) app.eyemail.authentication.SessionExpired.announce()
                    throw ApiError(readError(raw))
                }
                JSONObject(raw)
            }
        }

    /** Every address this account has saved, as name to address. */
    suspend fun contacts(token: String): List<Pair<String, String>> = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("${BuildConfig.BACKEND_URL}/api/contacts")
            .header("Authorization", "Bearer $token")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                if (response.code == 401) app.eyemail.authentication.SessionExpired.announce()
                throw ApiError(readError(raw))
            }
            val rows = JSONObject(raw).optJSONArray("contacts") ?: JSONArray()
            (0 until rows.length()).mapNotNull { i ->
                val o = rows.optJSONObject(i) ?: return@mapNotNull null
                val email = o.optString("email", "")
                if (email.isBlank()) null else o.optString("name", "") to email
            }
        }
    }

    /** Remember one address, so it can be typed by name next time. */
    suspend fun saveContact(token: String, email: String, name: String = "") = withContext(Dispatchers.IO) {
        val body = JSONObject().put("email", email).put("name", name)
        val request = Request.Builder()
            .url("${BuildConfig.BACKEND_URL}/api/contacts")
            .header("Authorization", "Bearer $token")
            .post(body.toString().toRequestBody(JSON))
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                if (response.code == 401) app.eyemail.authentication.SessionExpired.announce()
                throw ApiError(readError(response.body?.string().orEmpty()))
            }
        }
    }

    /** The plan on the account, and whether payments are switched on. */
    suspend fun billingStatus(token: String): JSONObject = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("${BuildConfig.BACKEND_URL}/api/billing/status")
            .header("Authorization", "Bearer $token")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                if (response.code == 401) app.eyemail.authentication.SessionExpired.announce()
                throw ApiError(readError(raw))
            }
            JSONObject(raw)
        }
    }

    /** Ask the server to start a payment for a plan. */
    suspend fun billingOrder(token: String, plan: String): JSONObject = withContext(Dispatchers.IO) {
        val body = JSONObject().put("plan", plan)
        val request = Request.Builder()
            .url("${BuildConfig.BACKEND_URL}/api/billing/order")
            .header("Authorization", "Bearer $token")
            .post(body.toString().toRequestBody(JSON))
            .build()
        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                if (response.code == 401) app.eyemail.authentication.SessionExpired.announce()
                throw ApiError(readError(raw))
            }
            JSONObject(raw)
        }
    }

    /** The one address this person gives to apps, who has used it, and what is blocked. */
    suspend fun connectionLink(token: String): JSONObject = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("${BuildConfig.BACKEND_URL}/api/mcp/link")
            .header("Authorization", "Bearer $token")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                if (response.code == 401) app.eyemail.authentication.SessionExpired.announce()
                throw ApiError(readError(raw))
            }
            JSONObject(raw)
        }
    }

    /** Make the address, or regenerate it, which disconnects every app at once. */
    suspend fun makeLink(token: String): JSONObject = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("${BuildConfig.BACKEND_URL}/api/mcp/link")
            .header("Authorization", "Bearer $token")
            .post(JSONObject().toString().toRequestBody(JSON))
            .build()
        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                if (response.code == 401) app.eyemail.authentication.SessionExpired.announce()
                throw ApiError(readError(raw))
            }
            JSONObject(raw)
        }
    }

    /** Stop one app by the name it announced, or let it back in. */
    suspend fun setAppBlocked(token: String, key: String, blocked: Boolean) = withContext(Dispatchers.IO) {
        val action = if (blocked) "revoke" else "allow"
        val request = Request.Builder()
            .url("${BuildConfig.BACKEND_URL}/api/mcp/apps/$key/$action")
            .header("Authorization", "Bearer $token")
            .post(JSONObject().toString().toRequestBody(JSON))
            .build()
        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                if (response.code == 401) app.eyemail.authentication.SessionExpired.announce()
                throw ApiError(readError(raw))
            }
        }
    }
}
