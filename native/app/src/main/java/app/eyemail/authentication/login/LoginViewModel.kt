package app.eyemail.authentication.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.eyemail.authentication.AuthSessionStore
import app.eyemail.authentication.EyemailAuthService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LoginViewModel : ViewModel() {

    private val _state = MutableStateFlow(LoginState())
    val state: StateFlow<LoginState> = _state.asStateFlow()

    private val _signedIn = MutableStateFlow(false)
    val signedIn: StateFlow<Boolean> = _signedIn.asStateFlow()

    /** Which door is open: the personal mailbox or the business one. */
    fun onKind(value: String) = _state.update {
        it.copy(kind = if (value == "business") "business" else "personal", error = "")
    }

    /** The terms box. Remembered on this device, so the next sign in starts ticked. */
    fun onAgree(value: Boolean) {
        AuthSessionStore.setTermsAgreed(value)
        _state.update { it.copy(agreed = value, error = "") }
    }

    init {
        _state.update { it.copy(agreed = AuthSessionStore.termsAgreed()) }
    }

    /** The screen calls this once it has navigated, so the event is used only once. */
    fun consumeSignedIn() {
        _signedIn.value = false
    }

    /** Coming back to this screen always starts from a clean form. */
    fun reset() {
        _state.update {
            it.copy(busy = false, error = "", agreed = AuthSessionStore.termsAgreed())
        }
    }

    /** Clear the form for a different account, after a refusal. */
    fun startOver() {
        // The device already agreed to the terms, so a clean form keeps that tick.
        _state.update { LoginState(agreed = AuthSessionStore.termsAgreed()) }
    }

    /** The one time code came back from the Indo Account page: finish the sign in with it. */
    fun signInWithCode(code: String) {
        if (code.isBlank()) {
            _state.update { it.copy(error = "The sign in did not come back with a code. Try again.") }
            return
        }
        _state.update { it.copy(busy = true, error = "") }

        viewModelScope.launch {
            try {
                val session = EyemailAuthService.exchangeIndoCode(code, _state.value.kind)

                if (!AuthSessionStore.isReady()) {
                    _state.update {
                        it.copy(busy = false, error = "The app could not store the sign in. Restart and try again.")
                    }
                    return@launch
                }
                AuthSessionStore.save(session)
                _state.update { it.copy(busy = false) }
                _signedIn.value = true
            } catch (e: Exception) {
                val raw = e.message.orEmpty()
                val readable = when {
                    raw.contains("Unable to resolve host") ||
                        raw.contains("Failed to connect") ||
                        raw.contains("timeout", ignoreCase = true) ||
                        raw.contains("SocketTimeout") ||
                        e is java.net.UnknownHostException ||
                        e is java.net.SocketTimeoutException ||
                        e is java.io.IOException ->
                        "No internet connection. Check your network and try again."
                    raw.isBlank() -> "Could not sign in. Try again in a moment."
                    else -> raw
                }
                _state.update { it.copy(busy = false, error = readable) }
            }
        }
    }
}
