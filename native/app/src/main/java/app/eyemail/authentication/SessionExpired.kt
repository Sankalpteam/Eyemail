package app.eyemail.authentication

/**
 * A refused sign in, announced in one place.
 *
 * When the server answers 401 the token is no longer good, and every screen would otherwise
 * keep showing "could not load" with no way back. The app sets one handler here, and the
 * repository tells it the moment it happens.
 */
object SessionExpired {

    @Volatile
    private var handler: (() -> Unit)? = null

    fun onExpired(action: () -> Unit) {
        handler = action
    }

    /** Called by the repository. Safe to call from any thread. */
    fun announce() {
        val action = handler ?: return
        // The session is cleared first, so a screen that redraws cannot start another call.
        AuthSessionStore.clear()
        action()
    }
}
