package app.eyemail.authentication

/**
 * Keeps the session in hand.
 *
 * It used to renew a Firebase id token every hour, because that token really did die after
 * an hour. The sign in is an Indo Account session name now: it lasts thirty days and the
 * server replaces the token behind it when that token runs out, so there is nothing here
 * to renew and no Firebase call to make.
 */
object SessionKeeper {

    @Volatile
    private var lastError: String = ""

    fun error(): String = lastError

    /** The session name every call carries. Blank means the person is not signed in. */
    suspend fun validToken(): String {
        val current = AuthSessionStore.token().orEmpty()
        if (current.isBlank()) lastError = "not signed in"
        return current
    }
}
