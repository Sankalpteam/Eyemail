package app.eyemail.home.approvals

/** A mail a connected app prepared, waiting for this person's yes. */
data class PendingMail(
    val id: String,
    val to: String,
    val subject: String,
    val body: String,
    val createdAt: String,
)

/** What the approval bar is showing. */
data class ApprovalState(
    val items: List<PendingMail> = emptyList(),
    val working: Boolean = false,
    val error: String = "",
)
