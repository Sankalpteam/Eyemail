package app.eyemail.settings.account

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.eyemail.Ey
import app.eyemail.authentication.Alert
import app.eyemail.settings.SectionTitle
import app.eyemail.settings.SettingRow
import app.eyemail.settings.SmallButton

@Composable
fun AccountSection(
    state: AccountState,
    onName: (String) -> Unit,
    onSendReset: () -> Unit,
    onSignOutAll: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth().padding(14.dp)) {
        SectionTitle("Account")

        SettingRow(
            "Display name",
            "Shown on this phone. Mail you send carries the name on your account",
            wide = true,
        ) {
            OutlinedTextField(
                value = state.displayName,
                onValueChange = onName,
                singleLine = true,
                placeholder = { Text("Your name", fontSize = 13.sp, color = Ey.Text3) },
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Ey.Accent,
                    unfocusedBorderColor = Ey.Border,
                    focusedContainerColor = Ey.Surface,
                    unfocusedContainerColor = Ey.Surface,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        SettingRow("Eyemail address", "Your address is also your account id") {
            Text(state.email.ifBlank { "-" }, fontSize = 12.sp, color = Ey.Text2)
        }

        SettingRow("Recovery email", "Password reset and codes go here") {
            Text(state.recoveryEmail.ifBlank { "not set" }, fontSize = 12.sp, color = Ey.Text2)
        }

        SettingRow("Password", "We mail you a reset link, we never show or store your password") {
            SmallButton(
                text = if (state.sendingReset) "Sending..." else "Send reset link",
                enabled = !state.sendingReset && state.email.isNotBlank(),
                onClick = onSendReset,
            )
        }

        Alert(state.resetError, isError = true)
        Alert(state.resetNote, isError = false)

        SettingRow("Sign out of all devices", "Every phone and laptop must sign in again") {
            SmallButton(
                text = if (state.signingOutAll) "Signing out..." else "Sign out everywhere",
                enabled = !state.signingOutAll && !state.deleting,
                onClick = onSignOutAll,
            )
        }

        val confirmState = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
        val typedState = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
        val confirmDelete = confirmState.value
        // The web asks for the address to be typed. Deleting a mailbox is the one action with
        // no way back, so the phone asks the same, not one tap and one tap.
        val typedRight = typedState.value.trim().equals(state.email.trim(), ignoreCase = true)

        SettingRow(
            "Delete my account",
            "Removes the mailbox, its mail and the login. Cannot be undone.",
        ) {
            SmallButton(
                text = if (state.deleting) "Deleting..." else "Delete account",
                enabled = !state.deleting && !state.signingOutAll,
                onClick = { confirmState.value = true },
            )
        }

        if (confirmDelete) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { confirmState.value = false },
                title = {
                    Text("Delete this account?", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Ey.Text)
                },
                text = {
                    Column {
                        Text(
                            "The mailbox, every mail in it, and the login are removed for good. " +
                                "This cannot be undone, and no copy is kept.",
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                            color = Ey.Text2,
                        )
                        Spacer(androidx.compose.foundation.layout.height(12.dp))
                        Text(
                            "Type ${state.email} to confirm.",
                            fontSize = 12.sp,
                            color = Ey.Text3,
                        )
                        Spacer(androidx.compose.foundation.layout.height(6.dp))
                        OutlinedTextField(
                            value = typedState.value,
                            onValueChange = { typedState.value = it },
                            singleLine = true,
                            placeholder = { Text("your address", fontSize = 13.sp, color = Ey.Text3) },
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Ey.Danger,
                                unfocusedBorderColor = Ey.Border,
                                focusedContainerColor = Ey.Surface,
                                unfocusedContainerColor = Ey.Surface,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                },
                confirmButton = {
                    androidx.compose.material3.TextButton(
                        enabled = typedRight && !state.deleting,
                        onClick = {
                            confirmState.value = false
                            typedState.value = ""
                            onDelete()
                        },
                    ) {
                        Text(
                            if (typedRight) "Delete for good" else "Type the address",
                            color = if (typedRight) Ey.Danger else Ey.Text3,
                        )
                    }
                },
                dismissButton = {
                    androidx.compose.material3.TextButton(onClick = {
                        confirmState.value = false
                        typedState.value = ""
                    }) {
                        Text("Keep it", color = Ey.Text3)
                    }
                },
            )
        }

        Alert(state.actionError, isError = true)
        Alert(state.actionNote, isError = false)

        Spacer(Modifier.height(4.dp))
    }
}
