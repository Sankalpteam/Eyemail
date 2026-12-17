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

/** One mail, as the app needs it. Firestore speaks in typed values; this is the plain shape. */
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
)

/**
 * Firestore over REST, plus the two backend calls the mailbox needs.
 *
 * The web app talks to Firestore directly with the browser SDK; here the same
 * documents are read and written with the same rules, using the signed in token.
 */
object MailRepository {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val JSON = "application/json; charset=utf-8".toMediaType()

    class ApiError(message: String) : Exception(message)

    /** ISO 8601 in UTC, made with the classes API 24 has, not java.time. */
    private fun isoNow(): String {
        val pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'"
        val format = java.text.SimpleDateFormat(pattern, java.util.Locale.US)
        format.timeZone = java.util.TimeZone.getTimeZone("UTC")
        return format.format(java.util.Date())
    }

    private fun docsUrl(uid: String, tail: String = ""): String {
        val project = BuildConfig.FIRESTORE_PROJECT
        val base = "https://firestore.googleapis.com/v1/projects/$project/databases/(default)/documents"
        return "$base/users/$uid/emails$tail"
    }

    private fun value(field: JSONObject?, name: String): String =
        field?.optJSONObject(name)?.optString("stringValue").orEmpty()

    private fun boolValue(field: JSONObject?, name: String): Boolean =
        field?.optJSONObject(name)?.optBoolean("booleanValue", false) ?: false

    private fun labels(field: JSONObject?): List<String> {
        val arr = field?.optJSONObject("labels")?.optJSONObject("arrayValue")?.optJSONArray("values")
            ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            arr.optJSONObject(i)?.optString("stringValue")?.takeIf { it.isNotBlank() }
        }
    }

    private fun toMail(doc: JSONObject): Mail {
        val fields = doc.optJSONObject("fields")
        val name = doc.optString("name")
        return Mail(
            id = name.substringAfterLast('/'),
            from = value(fields, "from"),
            fromName = value(fields, "fromName").ifBlank { value(fields, "from") },
            to = value(fields, "to"),
            subject = value(fields, "subject").ifBlank { "(No Subject)" },
            snippet = value(fields, "snippet"),
            body = value(fields, "body"),
            folder = value(fields, "folder").ifBlank { "inbox" },
            read = boolValue(fields, "read"),
            starred = boolValue(fields, "starred"),
            createdAt = value(fields, "createdAt"),
            labels = labels(fields),
            cc = readCc(fields),
        )
    }

    /** The server writes Cc twice: a list for the web, a joined string for the phone. */
    private fun readCc(fields: JSONObject?): String {
        val node = fields?.optJSONObject("cc") ?: return ""
        node.optString("stringValue").takeIf { it.isNotBlank() }?.let { return it }
        val values = node.optJSONObject("arrayValue")?.optJSONArray("values") ?: return ""
        return (0 until values.length()).mapNotNull { index ->
            values.optJSONObject(index)?.optString("stringValue")?.takeIf { it.isNotBlank() }
        }.joinToString(", ")
    }

    private suspend fun get(url: String, token: String): JSONObject = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(url).header("Authorization", "Bearer $token").get().build()
        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                if (response.code == 401) app.eyemail.authentication.SessionExpired.announce()
                throw ApiError(readError(raw))
            }
            JSONObject(raw)
        }
    }

    private suspend fun patch(url: String, token: String, fields: JSONObject): Unit = withContext(Dispatchers.IO) {
        val body = JSONObject().put("fields", fields).toString().toRequestBody(JSON)
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .patch(body)
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                if (response.code == 401) app.eyemail.authentication.SessionExpired.announce()
                throw ApiError(readError(response.body?.string().orEmpty()))
            }
        }
    }

    private suspend fun delete(url: String, token: String) = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(url).header("Authorization", "Bearer $token").delete().build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                if (response.code == 401) app.eyemail.authentication.SessionExpired.announce()
                throw ApiError(readError(response.body?.string().orEmpty()))
            }
        }
    }

    private fun readError(raw: String): String = runCatching {
        val json = if (raw.trimStart().startsWith("[")) {
            JSONArray(raw).optJSONObject(0)
        } else {
            JSONObject(raw)
        }
        json?.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
    }.getOrNull() ?: "Could not reach the mailbox."

    /**
     * One folder, newest first, asked of Firestore itself.
     *
     * A plain list call would return the newest mails of the whole mailbox and the
     * app would then filter them, which made Trash and Spam look empty whenever the
     * newest mail happened to be in the inbox. This asks for the folder.
     */
    suspend fun list(uid: String, token: String, folder: String, pageSize: Int = 50): List<Mail> {
        val query = JSONObject().put(
            "structuredQuery",
            JSONObject()
                .put("from", JSONArray().put(JSONObject().put("collectionId", "emails")))
                .put(
                    "where",
                    JSONObject().put(
                        "fieldFilter",
                        JSONObject()
                            .put("field", JSONObject().put("fieldPath", "folder"))
                            .put("op", "EQUAL")
                            .put("value", JSONObject().put("stringValue", folder)),
                    ),
                )
                // No orderBy here on purpose: folder plus a sort needs a composite
                // index, which this app cannot create. The list is sorted on the phone.
                .put("limit", pageSize),
        )

        val project = BuildConfig.FIRESTORE_PROJECT
        val url = "https://firestore.googleapis.com/v1/projects/$project/databases/(default)/documents" +
            "/users/$uid:runQuery"

        val raw = postForArray(url, token, query)
        val out = mutableListOf<Mail>()
        for (i in 0 until raw.length()) {
            val item = raw.optJSONObject(i) ?: continue
            val doc = item.optJSONObject("document") ?: continue   // rows without a document are the end
            out.add(toMail(doc))
        }
        return out.sortedByDescending { it.createdAt }
    }

    /** Starred is its own list, because the panel has a Starred row. */
    suspend fun listStarred(uid: String, token: String, pageSize: Int = 50): List<Mail> {
        val query = JSONObject().put(
            "structuredQuery",
            JSONObject()
                .put("from", JSONArray().put(JSONObject().put("collectionId", "emails")))
                .put(
                    "where",
                    JSONObject().put(
                        "fieldFilter",
                        JSONObject()
                            .put("field", JSONObject().put("fieldPath", "starred"))
                            .put("op", "EQUAL")
                            .put("value", JSONObject().put("booleanValue", true)),
                    ),
                )
                .put("limit", pageSize),
        )
        val project = BuildConfig.FIRESTORE_PROJECT
        val url = "https://firestore.googleapis.com/v1/projects/$project/databases/(default)/documents" +
            "/users/$uid:runQuery"
        val raw = postForArray(url, token, query)
        val out = mutableListOf<Mail>()
        for (i in 0 until raw.length()) {
            val doc = raw.optJSONObject(i)?.optJSONObject("document") ?: continue
            out.add(toMail(doc))
        }
        return out.sortedByDescending { it.createdAt }
    }

    private suspend fun postForArray(url: String, token: String, body: JSONObject): JSONArray =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $token")
                .post(body.toString().toRequestBody(JSON))
                .build()
            client.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                if (response.code == 401) app.eyemail.authentication.SessionExpired.announce()
                throw ApiError(readError(text))
            }
                // runQuery answers with an array of results, not one object.
                JSONArray(text)
            }
        }

    suspend fun setRead(uid: String, token: String, mailId: String, read: Boolean) {
        patch(docsUrl(uid, "/$mailId") + "?updateMask.fieldPaths=read", token,
            JSONObject().put("read", JSONObject().put("booleanValue", read)))
    }

    suspend fun setStarred(uid: String, token: String, mailId: String, starred: Boolean) {
        patch(docsUrl(uid, "/$mailId") + "?updateMask.fieldPaths=starred", token,
            JSONObject().put("starred", JSONObject().put("booleanValue", starred)))
    }

    suspend fun setLabels(uid: String, token: String, mailId: String, labels: List<String>) {
        val values = org.json.JSONArray()
        labels.forEach { values.put(JSONObject().put("stringValue", it)) }
        patch(
            docsUrl(uid, "/$mailId") + "?updateMask.fieldPaths=labels",
            token,
            JSONObject().put(
                "labels",
                JSONObject().put("arrayValue", JSONObject().put("values", values)),
            ),
        )
    }

    suspend fun moveTo(uid: String, token: String, mailId: String, folder: String) {
        // Trash keeps a clock from the moment the mail went in, not from when it arrived.
        // Only the folder is sent on every other move: writing a null into a masked field
        // made the whole patch fail, so a deleted mail stayed where it was.
        val fields = JSONObject().put("folder", JSONObject().put("stringValue", folder))
        // Firestore wants one parameter per field. A comma separated value is rejected as an
        // invalid property path, which is why every delete failed while a single field move
        // worked.
        var mask = "updateMask.fieldPaths=folder"
        if (folder == "trash") {
            fields.put("trashedAt", JSONObject().put("stringValue", java.time.Instant.now().toString()))
            mask += "&updateMask.fieldPaths=trashedAt"
        }
        patch(docsUrl(uid, "/$mailId") + "?$mask", token, fields)
    }

    suspend fun deleteForever(uid: String, token: String, mailId: String) {
        delete(docsUrl(uid, "/$mailId"), token)
    }

    /**
     * A draft is a mail in the drafts folder, marked as not sent. It is stored the same
     * way the web stores one, so it appears on both sides.
     */
    suspend fun saveDraft(
        uid: String,
        token: String,
        to: String,
        subject: String,
        body: String,
        cc: List<String> = emptyList(),
    ) {
        val fields = JSONObject()
            .put("from", JSONObject().put("stringValue", uid))
            .put("fromName", JSONObject().put("stringValue", "Me"))
            .put("to", JSONObject().put("stringValue", to))
            .put("cc", JSONObject().put("stringValue", cc.joinToString(", ")))
            .put("subject", JSONObject().put("stringValue", subject))
            .put("body", JSONObject().put("stringValue", body))
            .put("snippet", JSONObject().put("stringValue", body.take(120)))
            .put("folder", JSONObject().put("stringValue", "drafts"))
            .put("read", JSONObject().put("booleanValue", true))
            .put("starred", JSONObject().put("booleanValue", false))
            .put("createdAt", JSONObject().put("stringValue", isoNow()))

        val request = Request.Builder()
            .url(docsUrl(uid, ""))
            .header("Authorization", "Bearer $token")
            .post(JSONObject().put("fields", fields).toString().toRequestBody(JSON))
            .build()
        withContext(Dispatchers.IO) {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                if (response.code == 401) app.eyemail.authentication.SessionExpired.announce()
                throw ApiError(readError(response.body?.string().orEmpty()))
            }
            }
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
    ): Unit =
        withContext(Dispatchers.IO) {
            val payload = JSONObject()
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
    suspend fun registerPushToken(uid: String, token: String, fcmToken: String) {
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
