package app.eyemail.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.eyemail.BuildConfig
import app.eyemail.authentication.AuthSessionStore
import app.eyemail.authentication.SessionKeeper
import app.eyemail.authentication.EyemailAuthService
import app.eyemail.home.MailRepository
import app.eyemail.settings.about.AboutState
import app.eyemail.settings.notifications.NotificationPermission
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val onSignedOutEverywhere: () -> Unit = {},
    private val appContext: android.content.Context,
) : ViewModel() {

    private val _state = MutableStateFlow(SettingsState())
    val state: StateFlow<SettingsState> = _state.asStateFlow()

    init {
        // Everything this phone remembers, read once when the screen opens.
        _state.update {
            it.copy(
                account = it.account.copy(
                    displayName = SettingsStore.displayName(),
                    email = AuthSessionStore.email().orEmpty(),
                ),
                appearance = it.appearance.copy(
                    theme = SettingsStore.theme(),
                    density = SettingsStore.density(),
                ),
                mail = it.mail.copy(
                    signature = SettingsStore.signature(),
                    undoSeconds = SettingsStore.undoSeconds(),
                    confirmDelete = SettingsStore.confirmDelete(),
                ),
                notifications = it.notifications.copy(
                    enabled = SettingsStore.notifications() || NotificationPermission.isGranted(),
                    permissionGranted = NotificationPermission.isGranted(),
                ),
                about = AboutState(version = "1.0", domain = BuildConfig.DOMAIN_NAME),
            )
        }
        loadProfile()
    }

    /** Open one section on its own screen, over the list. */
    fun open(section: SettingsState.Section) {
        _state.update { it.copy(open = section, section = section) }
        if (section == SettingsState.Section.Notifications) refreshNotifications()
    }

    /** Back arrow: the list is still where it was, so only the section closes. */
    fun closeSection() {
        _state.update { it.copy(open = null) }
    }

    fun select(section: SettingsState.Section) {
        _state.update { it.copy(section = section) }
        if (section == SettingsState.Section.Notifications) refreshNotifications()
    }

    /** Ask the phone again. Called on every open, so nothing can go stale. */
    fun refreshNotifications() {
        val granted = NotificationPermission.isGranted()
        if (granted && !SettingsStore.notifications()) SettingsStore.setNotifications(true)
        _state.update {
            it.copy(
                notifications = it.notifications.copy(
                    enabled = granted || SettingsStore.notifications(),
                    permissionGranted = granted,
                    blocked = false,
                ),
            )
        }
    }

    /** Ask the server to notify this phone now, and say what it answered. */
    fun testPush() {
        _state.update { it.copy(notifications = it.notifications.copy(testing = true, testResult = "")) }
        viewModelScope.launch {
            val result = runCatching {
                MailRepository.pushTest(SessionKeeper.validToken())
            }
            val (ok, text) = result.fold(
                onSuccess = { answer ->
                    when {
                        answer.tokens == 0 ->
                            false to "The server has no phone registered for this account."
                        answer.sent > 0 ->
                            true to "Sent to ${answer.sent} phone. If nothing appeared, Android blocked it."
                        else ->
                            false to "The server has ${answer.tokens} phone but sending failed: ${answer.error}"
                    }
                },
                onFailure = { error -> false to (error.message ?: "The server could not be reached.") },
            )
            _state.update {
                it.copy(notifications = it.notifications.copy(testing = false, testOk = ok, testResult = text))
            }
        }
    }

    /** Ask the server what it did with the last real mail. */
    fun checkLastPush() {
        _state.update { it.copy(notifications = it.notifications.copy(testing = true, testResult = "")) }
        viewModelScope.launch {
            val last = runCatching {
                MailRepository.lastPushStatus(SessionKeeper.validToken())
            }
            val text = last.fold(
                onSuccess = { status ->
                    when {
                        status.at.isBlank() ->
                            "No mail has arrived since this was switched on. Send one, then check again."
                        status.sent > 0 ->
                            "Last mail: sent to ${status.sent} phone. If it did not show, Android blocked it."
                        status.error.isNotBlank() ->
                            "Last mail: the server failed. ${status.error}"
                        status.phones == 0 ->
                            "Last mail: the server has no phone for this account."
                        else ->
                            "Last mail: nothing was sent, ${status.phones} phone registered."
                    }
                },
                onFailure = { error -> error.message ?: "The server could not be reached." },
            )
            _state.update {
                it.copy(notifications = it.notifications.copy(testing = false, testOk = false, testResult = text))
            }
        }
    }

    private fun loadProfile() {
        _state.update { it.copy(loading = true, error = "") }
        viewModelScope.launch {
            try {
                val profile = MailRepository.profile(SessionKeeper.validToken())
                _state.update {
                    it.copy(
                        loading = false,
                        account = it.account.copy(
                            recoveryEmail = profile.optString("recoveryEmail"),
                            displayName = it.account.displayName.ifBlank { profile.optString("name") },
                        ),
                        storage = it.storage.copy(
                            usedBytes = profile.optLong("storageUsedBytes", 0),
                            limitBytes = profile.optLong("storageLimitBytes", 1L shl 30),
                        ),
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, error = e.message ?: "Could not load the profile.") }
            }
        }
    }

    fun setName(value: String) {
        SettingsStore.setDisplayName(value)
        _state.update { it.copy(account = it.account.copy(displayName = value)) }
    }

    fun setTheme(value: String) {
        ThemeState.set(value)
        _state.update { it.copy(appearance = it.appearance.copy(theme = value)) }
    }

    fun setDensity(value: String) {
        ThemeState.setDensity(value)
        _state.update { it.copy(appearance = it.appearance.copy(density = value)) }
    }


    /** The plan on the account, read when the Billing page opens. */
    fun refreshBilling() {
        val token = AuthSessionStore.token() ?: return
        viewModelScope.launch {
            try {
                val data = MailRepository.billingStatus(token)
                _state.update {
                    it.copy(billing = it.billing.copy(
                        plan = data.optString("plan", "free"),
                        endsAt = data.optString("planEndsAt", ""),
                        configured = data.optBoolean("configured", false),
                        error = "",
                    ))
                }
            } catch (e: Exception) {
                _state.update { it.copy(billing = it.billing.copy(error = e.message ?: "Could not read your plan.")) }
            }
        }
    }

    /** Ask for a payment. The plan itself is switched on by the provider, not here. */
    fun buyPlan(plan: String) {
        val token = AuthSessionStore.token() ?: return
        viewModelScope.launch {
            _state.update { it.copy(billing = it.billing.copy(busy = true, error = "")) }
            try {
                MailRepository.billingOrder(token, plan)
                _state.update {
                    it.copy(billing = it.billing.copy(
                        busy = false,
                        error = "The payment page is ready. Finish it there, and the plan changes by itself.",
                    ))
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(billing = it.billing.copy(busy = false, error = e.message ?: "Could not start the payment."))
                }
            }
        }
    }

    fun setSignature(value: String) {
        SettingsStore.setSignature(value)
        _state.update { it.copy(mail = it.mail.copy(signature = value)) }
    }

    fun setUndo(seconds: Int) {
        SettingsStore.setUndoSeconds(seconds)
        _state.update { it.copy(mail = it.mail.copy(undoSeconds = seconds)) }
    }

    fun setConfirmDelete(value: Boolean) {
        SettingsStore.setConfirmDelete(value)
        _state.update { it.copy(mail = it.mail.copy(confirmDelete = value)) }
    }

    fun setNotifications(enabled: Boolean, granted: Boolean, blocked: Boolean) {
        SettingsStore.setNotifications(enabled)
        // With the app closed the system draws the alert, so the server has to know as well,
        // or the switch only works while the app is open.
        if (enabled) {
            app.eyemail.push.PushRegistrar.ensureRegistered(appContext, reason = "alerts turned on")
        } else {
            app.eyemail.push.PushRegistrar.unregister(appContext)
        }
        _state.update {
            it.copy(notifications = it.notifications.copy(enabled = enabled, permissionGranted = granted, blocked = blocked))
        }
    }

    fun signOutEverywhere() {
        _state.update { it.copy(account = it.account.copy(signingOutAll = true, actionNote = "", actionError = "")) }
        viewModelScope.launch {
            try {
                EyemailAuthService.signOutAll(SessionKeeper.validToken())
                // The tokens are dead on the server, so the session here goes too, and with
                // it anything half written in this phone's composer.
                AuthSessionStore.clear()
                app.eyemail.home.compose.ComposeDraftStore.clear(appContext)
                _state.update {
                    it.copy(account = it.account.copy(signingOutAll = false, actionNote = "Every device has been signed out."))
                }
                onSignedOutEverywhere()
            } catch (e: Exception) {
                _state.update {
                    it.copy(account = it.account.copy(signingOutAll = false, actionError = e.message ?: "Could not sign out the other devices."))
                }
            }
        }
    }

    fun deleteAccount(onDeleted: () -> Unit) {
        _state.update { it.copy(account = it.account.copy(deleting = true, actionNote = "", actionError = "")) }
        viewModelScope.launch {
            try {
                EyemailAuthService.deleteAccount(SessionKeeper.validToken())
                AuthSessionStore.clear()
                app.eyemail.home.compose.ComposeDraftStore.clear(appContext)
                SettingsStore.clear()
                _state.update { it.copy(account = it.account.copy(deleting = false)) }
                onDeleted()
            } catch (e: Exception) {
                _state.update {
                    it.copy(account = it.account.copy(deleting = false, actionError = e.message ?: "Could not delete the account."))
                }
            }
        }
    }

    /** Password is never set here: the server mails a link to the recovery address. */
    fun sendResetLink() {
        _state.update { it.copy(account = it.account.copy(sendingReset = true, resetNote = "", resetError = "")) }
        viewModelScope.launch {
            try {
                val masked = EyemailAuthService.forgotPassword(_state.value.account.email)
                _state.update {
                    it.copy(
                        accountType = profile.optString("accountType", "personal"),
                        account = it.account.copy(
                            sendingReset = false,
                            resetNote = "Reset link sent to $masked. Check Inbox and Spam.",
                        ),
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        account = it.account.copy(
                            sendingReset = false,
                            resetError = e.message ?: "Could not send the reset mail.",
                        ),
                    )
                }
            }
        }
    }
}
