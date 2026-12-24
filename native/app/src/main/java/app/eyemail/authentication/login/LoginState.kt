package app.eyemail.authentication.login

/** Everything the sign-in screen can show, in one value. */
data class LoginState(
    // "personal" or "business": the two doors on the sign in screen.
    val kind: String = "personal",
    val busy: Boolean = false,
    val error: String = "",
    val agreed: Boolean = false,
) {
    /** The terms box is the only thing that must be ticked before the door opens. */
    val canSubmit: Boolean
        get() = !busy && agreed
}
