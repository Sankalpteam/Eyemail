package app.eyemail.settings.connections

/** One app that has been given an address to this mailbox. */
data class ConnectedApp(
    val id: String,
    val name: String,
    val createdAt: String,
    val lastUsedAt: String,
    val uses: Int,
)

/** What the Connections screen is showing at this moment. */
data class ConnectionsState(
    val apps: List<ConnectedApp> = emptyList(),
    val loading: Boolean = false,
    val error: String = "",
    /** The address just made. Shown once, then cleared when the screen closes. */
    val newAddress: String = "",
    val newAddressName: String = "",
    val working: Boolean = false,
)
