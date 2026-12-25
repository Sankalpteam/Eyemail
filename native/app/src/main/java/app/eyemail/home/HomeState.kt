package app.eyemail.home

/** Which folder is open, what is being searched, and what came back. */
data class HomeState(
    // "personal" or "business". A personal mailbox is never offered a domain.
    val accountType: String = "personal",
    val addresses: List<Pair<String, String>> = emptyList(),
    val contacts: List<Pair<String, String>> = emptyList(),
    val folder: String = "inbox",
    // The chips above the list, as the web has them: all, unread, starred, this month.
    val filter: String = "all",
    val mails: List<Mail> = emptyList(),
    val query: String = "",
    val openMailId: String? = null,
    val openMailCopy: Mail? = null,
    val loading: Boolean = false,
    val error: String = "",
    val storageUsed: Long = 0,
    val storageLimit: Long = 1L shl 30,
    val labels: List<String> = emptyList(),
    val selectedLabel: String? = null,
    val selected: Set<String> = emptySet(),
    val pageSize: Int = 50,
    val canLoadMore: Boolean = false,
    val searching: Boolean = false,
    val pushRegistered: Boolean = false,
    val mailboxMissing: Boolean = false,
) {
    val selecting: Boolean get() = selected.isNotEmpty()

    val visible: List<Mail>
        get() {
            val base = mails.filter { mail ->
                when (folder) {
                    // "all" is every mail, from every folder, exactly as on the web.
                    "all" -> true
                    "starred" -> mail.starred && mail.folder != "trash"
                    "labels" -> mail.folder != "trash" && mail.labels.isNotEmpty() &&
                        (selectedLabel == null || mail.labels.contains(selectedLabel))
                    else -> mail.folder == folder
                }
            }
            val chips = when (filter) {
                "unread" -> base.filter { !it.read }
                "starred" -> base.filter { it.starred }
                "month" -> base.filter { thisMonth(it.createdAt) }
                else -> base
            }
            if (query.isBlank()) return chips
            val parsed = app.eyemail.home.search.SearchQuery.parse(query)
            return chips.filter(parsed::matches)
        }

    val openMail: Mail?
        get() = openMailCopy ?: mails.firstOrNull { it.id == openMailId }

    val unreadCount: Int
        get() = mails.count { it.folder == "inbox" && !it.read }

    val storageFull: Boolean
        get() = storageLimit > 0 && storageUsed >= storageLimit
}

/** True when the mail came this calendar month, the way the web's "This month" chip reads. */
private fun thisMonth(stamp: String): Boolean {
    return try {
        val date = java.time.OffsetDateTime.parse(stamp)
        val now = java.time.OffsetDateTime.now()
        date.year == now.year && date.monthValue == now.monthValue
    } catch (_: Exception) {
        false
    }
}
