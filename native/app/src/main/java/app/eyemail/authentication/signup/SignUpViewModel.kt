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

/**
 * The create account door.
 *
 * The account is made on the Indo Account page inside the app. All this does is finish the
 * sign in with the code that comes back, the same way the sign in door does.
 */
class SignUpViewModel : ViewModel() {

    private val _state = MutableStateFlow(SignUpState())
    val state: StateFlow<SignUpState> = _state.asStateFlow()

    private val _signedIn = MutableStateFlow(false)
    val signedIn: StateFlow<Boolean> = _signedIn.asStateFlow()

    fun consumeSignedIn() {
        _signedIn.value = false
    }

    fun finishWithCode(code: String) {
        if (code.isBlank()) {
            _state.update { it.copy(error = "The account page did not come back with a code. Try again.") }
            return
        }
        _state.update { it.copy(busy = true, error = "") }

        viewModelScope.launch {
            try {
                val session = EyemailAuthService.exchangeIndoCode(code, "personal")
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
                        e is java.net.UnknownHostException ||
                        e is java.net.SocketTimeoutException ||
                        e is java.io.IOException ->
                        "No internet connection. Check your network and try again."
                    raw.isBlank() -> "Could not finish creating the account. Try again in a moment."
                    else -> raw
                }
                _state.update { it.copy(busy = false, error = readable) }
            }
        }
    }
}
