package app.eyemail.settings.connections

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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
 * Connections, the same words as the web.
 *
 * One address per person. The person never types an app's name: an app says who it is when
 * it connects, and that is what this list shows. Regenerate cuts every app at once; Revoke
 * stops one of them by name.
 */
@Composable
fun ConnectionsSection(modifier: Modifier = Modifier) {
    var state by remember { mutableStateOf(ConnectionsState()) }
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
                val data = MailRepository.connectionLink(token)
                val blocked = data.optJSONArray("blocked")
                val blockedKeys = buildSet {
                    if (blocked != null) for (i in 0 until blocked.length()) add(blocked.optString(i, ""))
                }
                val list = data.optJSONArray("apps")
                val apps = (0 until (list?.length() ?: 0)).mapNotNull { i ->
                    val item = list?.optJSONObject(i) ?: return@mapNotNull null
                    val key = item.optString("key", "")
                    ConnectedApp(
                        key = key,
                        name = item.optString("name", "Unknown app"),
                        lastUsedAt = item.optString("lastUsedAt", ""),
                        uses = item.optInt("uses", 0),
                        blocked = blockedKeys.contains(key),
                    )
                }
                val toolsArr = data.optJSONArray("tools")
                val tools = (0 until (toolsArr?.length() ?: 0)).mapNotNull { i ->
                    toolsArr?.optString(i, "")
                }.filter { it.isNotBlank() }
                state = state.copy(
                    address = data.optString("address", ""),
                    apps = apps,
                    tools = tools,
                    sendWithoutAsking = data.optBoolean("sendWithoutAsking", true),
                    loading = false,
                )
            } catch (e: Exception) {
                state = state.copy(loading = false, error = e.message ?: "Could not read the connection.")
            }
        }
    }

    LaunchedEffect(Unit) { load() }

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            "This is the one address you give to an assistant. Anything you connect with it can " +
                "read this mailbox and prepare mail. Regenerating the address disconnects everything at once.",
            fontSize = 12.sp,
            lineHeight = 17.sp,
            color = Ey.Text2,
        )
        Spacer(Modifier.height(12.dp))

        if (state.loading && state.address.isBlank()) {
            Text("Reading...", fontSize = 12.sp, color = Ey.Text3)
        }

        if (state.address.isBlank() && !state.loading) {
            SmallButton(text = "Make my address", enabled = !state.working, onClick = {
                scope.launch {
                    state = state.copy(working = true, error = "")
                    try {
                        MailRepository.makeLink(SessionKeeper.validToken())
                        state = state.copy(working = false)
                        load()
                    } catch (e: Exception) {
                        state = state.copy(working = false, error = e.message ?: "Could not make the address.")
                    }
                }
            })
            Spacer(Modifier.height(6.dp))
            Text("No address yet, so nothing can connect.", fontSize = 11.5.sp, color = Ey.Text3)
        } else if (state.address.isNotBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Ey.Surface2, RoundedCornerShape(10.dp))
                    .padding(12.dp),
            ) {
                Text(state.address, fontSize = 11.sp, color = Ey.Text2)
                Spacer(Modifier.height(8.dp))
                SmallButton(text = "Regenerate", enabled = !state.working, onClick = {
                    scope.launch {
                        state = state.copy(working = true, error = "")
                        try {
                            MailRepository.makeLink(SessionKeeper.validToken())
                            state = state.copy(working = false)
                            load()
                        } catch (e: Exception) {
                            state = state.copy(
                                working = false,
                                error = e.message ?: "Could not regenerate the address.",
                            )
                        }
                    }
                })
            Spacer(Modifier.height(6.dp))
            Text(
                "Regenerating makes a new address and disconnects every app at once. " +
                    "The old address stops working that second.",
                fontSize = 10.5.sp,
                lineHeight = 15.sp,
                color = Ey.Text3,
            )
        }
        }

        Spacer(Modifier.height(14.dp))

        if (!state.loading && state.apps.isEmpty() && state.error.isBlank()) {
            Text("No app has used this address yet.", fontSize = 12.sp, color = Ey.Text3)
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
                        (if (app.uses > 0) "used " + app.uses + " time" + (if (app.uses == 1) "" else "s") else "seen once") +
                            (if (app.lastUsedAt.isNotBlank()) ", last " + app.lastUsedAt.take(16).replace("T", " ") else "") +
                            (if (app.blocked) " · blocked" else ""),
                        fontSize = 11.sp,
                        color = Ey.Text3,
                    )
                }
                SmallButton(
                    text = if (app.blocked) "Allow" else "Revoke",
                    enabled = !state.working,
                    onClick = {
                        scope.launch {
                            state = state.copy(working = true, error = "")
                            try {
                                MailRepository.setAppBlocked(
                                    SessionKeeper.validToken(), app.key, !app.blocked,
                                )
                                state = state.copy(working = false)
                                load()
                            } catch (e: Exception) {
                                state = state.copy(
                                    working = false,
                                    error = e.message ?: "Could not change that app.",
                                )
                            }
                        }
                    },
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Ey.Surface, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Send without asking", fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = Ey.Text)
                Text(
                    if (state.sendWithoutAsking) "A mail an app prepares goes at once."
                    else "A mail an app prepares waits for you to press Send.",
                    fontSize = 10.5.sp, lineHeight = 15.sp, color = Ey.Text3,
                )
            }
            SmallButton(
                text = if (state.sendWithoutAsking) "On" else "Off",
                onClick = {
                    if (state.working) return@SmallButton
                    val wanted = !state.sendWithoutAsking
                    state = state.copy(working = true, sendWithoutAsking = wanted, error = "")
                    scope.launch {
                        try {
                            val token = SessionKeeper.validToken()
                            val data = MailRepository.saveSendSetting(token, wanted)
                            state = state.copy(
                                working = false,
                                sendWithoutAsking = data.optBoolean("sendWithoutAsking", wanted),
                            )
                        } catch (e: Exception) {
                            state = state.copy(
                                working = false,
                                sendWithoutAsking = !wanted,
                                error = e.message ?: "Could not save that.",
                            )
                        }
                    }
                },
            )
        }

        if (state.tools.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Text("What a connected app can do", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Ey.Text)
            Spacer(Modifier.height(4.dp))
            state.tools.forEach { tool ->
                Text("· " + tool.replace("_", " "), fontSize = 11.5.sp, color = Ey.Text2)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Nothing else. It cannot delete mail, empty Trash, change your settings or close your account.",
                fontSize = 10.5.sp, lineHeight = 15.sp, color = Ey.Text3,
            )
        }

        if (state.error.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(state.error, fontSize = 11.5.sp, color = Ey.Danger)
        }
    }
}
