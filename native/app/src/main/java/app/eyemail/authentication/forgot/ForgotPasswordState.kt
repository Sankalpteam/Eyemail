package app.eyemail.authentication.forgot

data class ForgotPasswordState(
    val error: String = "",
    val busy: Boolean = false,
)
