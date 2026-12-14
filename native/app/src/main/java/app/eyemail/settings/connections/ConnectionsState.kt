package app.eyemail.settings.connections

/** One app that has used this person's address, by the name it announced. */
data class ConnectedApp(
    val key: String,
    val name: String,
    val lastUsedAt: String,
    val uses: Int,
    val blocked: Boolean,
)

/** What the Connections screen is showing at this moment. */
data class ConnectionsState(
    val address: String = "",
    val apps: List<ConnectedApp> = emptyList(),
    val loading: Boolean = false,
    val working: Boolean = false,
    val error: String = "",
    val tools: List<String> = emptyList(),
    val sendWithoutAsking: Boolean = true,
)
