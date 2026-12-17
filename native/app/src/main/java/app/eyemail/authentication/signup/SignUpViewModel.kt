package app.eyemail.authentication.signup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.eyemail.authentication.AuthSessionStore
import app.eyemail.authentication.EyemailAuthService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The date on the Terms of Use page, so what was accepted can be named exactly. */
private const val TERMS_VERSION = "2026-11-27"

class SignUpViewModel : ViewModel() {

    private val _state = MutableStateFlow(SignUpState())
    val state: StateFlow<SignUpState> = _state.asStateFlow()

    private val _signedIn = MutableStateFlow(false)
    val signedIn: StateFlow<Boolean> = _signedIn.asStateFlow()

    /** The screen calls this once it has navigated, so the event fires only once. */
    fun consumeSignedIn() {
        _signedIn.value = false
    }

    /** Coming back always starts at the form with nothing half filled in. */
    fun reset() {
        _state.value = SignUpState()
    }

    fun setAccountType(kind: String) {
        val clean = if (kind == "business") "business" else "personal"
        _state.update { it.copy(accountType = clean, error = "") }
    }

    fun onName(value: String) = _state.update { it.copy(name = value, error = "") }

    fun onUsername(value: String) = _state.update {
        it.copy(
            // Lower case, only the characters an address may hold, and never longer than the
            // server allows, so the field cannot send something it will refuse.
            username = value.lowercase()
                .filter { c -> c.isLetterOrDigit() || c == '.' || c == '_' }
                .take(30),
            error = "",
        )
    }

    fun onRecovery(value: String) = _state.update { it.copy(recovery = value, error = "") }

    fun onPassword(value: String) = _state.update { it.copy(password = value, error = "") }

    fun onOtp(value: String) = _state.update {
        it.copy(otp = value.filter { c -> c.isDigit() }.take(6), error = "")
    }

    fun backToForm() = _state.update { it.copy(step = SignUpState.Step.Form, otp = "", error = "") }

    /** Step one: the server creates the login, then we sign in for a token. */
    /** The terms box, which is never ticked for the person. */
    fun onAgree(value: Boolean) = _state.update {
        it.copy(
            agreed = value,
            error = "",
            // The time the box was ticked, kept so the server can record when it happened
            // rather than when the account happened to finish.
            termsAcceptedAt = if (value) java.time.Instant.now().toString() else "",
        )
    }

    fun createAccount() {
        if (!_state.value.agreed) {
            _state.update {
                it.copy(error = "Tick the box to agree to the Terms of Use and the Privacy Policy.")
            }
            return
        }
        val current = _state.value
        if (!current.canCreate) return
        _state.update { it.copy(busy = true, error = "") }

        viewModelScope.launch {
            try {
                val result = EyemailAuthService.signup(
                    username = current.username.trim(),
                    name = current.name.trim(),
                    recoveryEmail = current.recovery.trim().lowercase(),
                    password = current.password,
                )
                val session = EyemailAuthService.signIn(result.email, current.password)
                lastCodeSentAt = System.currentTimeMillis()
                _state.update {
                    it.copy(
                        busy = false,
                        step = SignUpState.Step.Code,
                        pendingEmail = result.email,
                        pendingMasked = result.maskedRecoveryEmail,
                        pendingToken = session.idToken,
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(busy = false, error = e.message ?: "Could not create the account.") }
            }
        }
    }

    /** Step two: prove the recovery mail, register the mailbox, sign in for real. */
    fun verifyCode() {
        val current = _state.value
        if (!current.canVerify) return
        _state.update { it.copy(busy = true, error = "", note = "") }

        viewModelScope.launch {
            try {
                EyemailAuthService.verifySignupOtp(current.otp, current.pendingToken)
                EyemailAuthService.registerMailbox(
                    username = current.pendingEmail.substringBefore("@"),
                    name = current.name.trim(),
                    recoveryEmail = current.recovery.trim().lowercase(),
                    idToken = current.pendingToken,
                    termsVersion = TERMS_VERSION,
                    termsAcceptedAt = current.termsAcceptedAt.ifBlank {
                        java.time.Instant.now().toString()
                    },
                    accountType = current.accountType,
                )
                // A fresh sign in, so the session carries a refresh token. Without it the
                // new account would stop working an hour later, with no way to renew.
                var signedIn: EyemailAuthService.Session? = null
                repeat(2) { attempt ->
                    if (signedIn == null) {
                        signedIn = runCatching {
                            EyemailAuthService.signIn(current.pendingEmail, current.password)
                        }.getOrNull()
                        if (signedIn == null) kotlinx.coroutines.delay(700)
                    }
                }
                val session = signedIn ?: EyemailAuthService.Session(
                    uid = EyemailAuthService.uidFromToken(current.pendingToken),
                    email = current.pendingEmail,
                    idToken = current.pendingToken,
                )
                AuthSessionStore.save(session)
                _state.update { it.copy(busy = false) }
                _signedIn.value = true
            } catch (e: Exception) {
                _state.update { it.copy(busy = false, error = e.message ?: "That code did not work.") }
            }
        }
    }

    private var lastCodeSentAt: Long = 0L

    fun resendCode() {
        val current = _state.value
        if (current.busy) return
        val waited = (System.currentTimeMillis() - lastCodeSentAt) / 1000
        if (lastCodeSentAt != 0L && waited < 60) {
            _state.update { it.copy(note = "Wait ${60 - waited}s before asking for another code.") }
            return
        }
        _state.update { it.copy(busy = true, error = "", note = "") }

        viewModelScope.launch {
            try {
                EyemailAuthService.sendSignupOtp(current.recovery.trim().lowercase())
                lastCodeSentAt = System.currentTimeMillis()
                _state.update { it.copy(busy = false, note = "A new code is on its way.") }
            } catch (e: Exception) {
                _state.update { it.copy(busy = false, error = e.message ?: "Could not send another code.") }
            }
        }
    }
}
