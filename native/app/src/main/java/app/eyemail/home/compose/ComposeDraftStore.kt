package app.eyemail.home.compose

import android.content.Context

/**
 * The words of a mail being written, kept on the phone while it is written.
 *
 * Before this existed, leaving the composer or closing the app threw away everything typed.
 * The web has kept drafts for a long time; this is the same promise on the phone, kept on
 * the device so it works with no connection.
 */
object ComposeDraftStore {

    private const val FILE = "eyemail_compose_draft"
    private const val KEY_TO = "to"
    private const val KEY_CC = "cc"
    private const val KEY_SUBJECT = "subject"
    private const val KEY_BODY = "body"
    private const val KEY_BCC = "bcc"

    data class Draft(
        val to: String,
        val cc: String,
        val bcc: String = "",
        val subject: String,
        val body: String,
    ) {
        val isEmpty: Boolean
            get() = to.isBlank() && cc.isBlank() && subject.isBlank() && body.isBlank()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun load(context: Context): Draft? {
        val p = prefs(context)
        val draft = Draft(
            to = p.getString(KEY_TO, "").orEmpty(),
            cc = p.getString(KEY_CC, "").orEmpty(),
            bcc = p.getString(KEY_BCC, "").orEmpty(),
            subject = p.getString(KEY_SUBJECT, "").orEmpty(),
            body = p.getString(KEY_BODY, "").orEmpty(),
        )
        return if (draft.isEmpty) null else draft
    }

    fun save(context: Context, draft: Draft) {
        if (draft.isEmpty) {
            clear(context)
            return
        }
        // Written now, not eventually. A force stop a moment after typing used to lose the
        // last words, because apply() hands the write to a background thread that the
        // stopped process never runs.
        prefs(context).edit()
            .putString(KEY_TO, draft.to)
            .putString(KEY_CC, draft.cc)
            .putString(KEY_BCC, draft.bcc)
            .putString(KEY_SUBJECT, draft.subject)
            .putString(KEY_BODY, draft.body)
            .commit()
    }

    /** Called once the mail has gone, so the next new mail starts clean. */
    fun clear(context: Context) {
        prefs(context).edit().clear().commit()
    }
}
