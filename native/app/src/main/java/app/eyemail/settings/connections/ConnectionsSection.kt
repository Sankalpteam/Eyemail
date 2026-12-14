package app.eyemail.settings.connections

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.eyemail.Ey
import app.eyemail.authentication.SessionKeeper
import app.eyemail.home.MailRepository
import app.eyemail.settings.SmallButton
import kotlinx.coroutines.launch

/**
 * Connections, the same screen as the web.
 *
 * The address for an app is shown once and never again: the server keeps a fingerprint,
 * not the address, so a database read cannot hand out a working one. That is why this
 * screen offers "make a new one" instead of showing an old one.
 */
@Composable
fun ConnectionsSection(modifier: Modifier = Modifier) {
    var state by remember { mutableStateOf(ConnectionsState()) }
    var name by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    fun load() {
        scope.launch {
            state = state.copy(loading = true, error = "")
            try {
                val token = SessionKeeper.validToken()
                if (token.isBlank()) {
                    state = state.copy(loading = false, error = "Sign in again.")
                    return@launch
                }
                val list = MailRepository.connections(token)
                val apps = (0 until list.length()).mapNotNull { i ->
                    val item = list.optJSONObject(i) ?: return@mapNotNull null
                    ConnectedApp(
                        id = item.optString("id", ""),
                        name = item.optString("name", "Connected app"),
                        createdAt = item.optString("createdAt", ""),
                        lastUsedAt = item.optString("lastUsedAt", ""),
                        uses = item.optInt("uses", 0),
                    )
                }
                state = state.copy(apps = apps, loading = false)
            } catch (e: Exception) {
                state = state.copy(loading = false, error = e.message ?: "Could not read the connected apps.")
            }
        }
    }

    LaunchedEffect(Unit) { load() }

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            "An assistant you already use can read this mailbox and prepare mail, after you " +
                "give it an address here. Each app gets its own address, and revoking one cuts only that one.",
            fontSize = 12.sp,
            lineHeight = 17.sp,
            color = Ey.Text2,
        )
        Spacer(Modifier.height(12.dp))

        if (state.loading && state.apps.isEmpty()) {
            Text("Reading...", fontSize = 12.sp, color = Ey.Text3)
        }

        state.apps.forEach { app ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .background(Ey.Surface2, RoundedCornerShape(10.dp))
                    .padding(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(app.name, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = Ey.Text)
                    Text(
                        if (app.uses > 0) {
                            "Used ${app.uses} time" + (if (app.uses == 1) "" else "s") +
                                if (app.lastUsedAt.isNotBlank()) ", last " + app.lastUsedAt.take(16).replace("T", " ") else ""
                        } else {
                            "Connected " + app.createdAt.take(10) + ", not used yet"
                        },
                        fontSize = 11.sp,
                        color = Ey.Text3,
                    )
                }
                SmallButton(
                    text = "Revoke",
                    enabled = !state.working,
                    onClick = {
                        scope.launch {
                            state = state.copy(working = true, error = "")
                            try {
                                val token = SessionKeeper.validToken()
                                MailRepository.revokeApp(token, app.id)
                                state = state.copy(working = false)
                                load()
                            } catch (e: Exception) {
                                state = state.copy(
                                    working = false,
                                    error = e.message ?: "Could not revoke that app.",
                                )
                            }
                        }
                    },
                )
            }
        }

        if (!state.loading && state.apps.isEmpty() && state.error.isBlank()) {
            Text(
                "No app is connected. Nothing can read this mailbox but you.",
                fontSize = 12.sp,
                color = Ey.Text3,
            )
        }

        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Name of the app, e.g. ChatGPT", fontSize = 11.5.sp) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        SmallButton(
            text = if (state.working) "Working..." else "Make an address",
            enabled = !state.working,
            onClick = {
                scope.launch {
                    state = state.copy(working = true, error = "", newAddress = "")
                    try {
                        val token = SessionKeeper.validToken()
                        val answer = MailRepository.connectApp(token, name.trim())
                        state = state.copy(
                            working = false,
                            newAddress = answer.optString("address", ""),
                            newAddressName = answer.optString("name", ""),
                        )
                        name = ""
                        load()
                    } catch (e: Exception) {
                        state = state.copy(working = false, error = e.message ?: "Could not make an address.")
                    }
                }
            },
        )

        if (state.newAddress.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Ey.Surface2, RoundedCornerShape(10.dp))
                    .padding(12.dp),
            ) {
                Text(
                    "Address for " + state.newAddressName,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Ey.Text,
                )
                Spacer(Modifier.height(4.dp))
                Text(state.newAddress, fontSize = 11.sp, color = Ey.Text2)
                Spacer(Modifier.height(6.dp))
                Text(
                    "This is shown once and is not stored anywhere it could be read back. " +
                        "Copy it now; if it is lost, make a new one.",
                    fontSize = 10.5.sp,
                    lineHeight = 15.sp,
                    color = Ey.Text3,
                )
            }
        }

        if (state.error.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(state.error, fontSize = 11.5.sp, color = Ey.Danger)
        }
    }
}
