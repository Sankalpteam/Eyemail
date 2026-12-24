package app.eyemail.authentication.signup

/** What the create account door can show. */
data class SignUpState(
    val busy: Boolean = false,
    val error: String = "",
)
