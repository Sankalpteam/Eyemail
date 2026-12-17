package app.eyemail.authentication.signup

/** The form, then the code. Both steps live in this one state. */
data class SignUpState(
    // "personal" or "business". Chosen on the first step, and it decides the rest.
    val accountType: String = "personal",
    val name: String = "",
    val username: String = "",
    val recovery: String = "",
    val password: String = "",
    val otp: String = "",
    val step: Step = Step.Form,
    val pendingEmail: String = "",
    val pendingMasked: String = "",
    val pendingToken: String = "",
    val busy: Boolean = false,
    val error: String = "",
    val note: String = "",
    val agreed: Boolean = false,
    val termsAcceptedAt: String = "",
) {
    enum class Step { Form, Code }

    val canCreate: Boolean
        get() = !busy && name.isNotBlank() && username.trim().length >= 3 &&
            recovery.contains("@") && password.length >= 6 && agreed

    val canVerify: Boolean
        get() = !busy && otp.length == 6
}
