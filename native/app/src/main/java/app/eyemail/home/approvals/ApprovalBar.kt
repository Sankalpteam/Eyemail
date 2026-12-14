package app.eyemail.home.approvals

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
 * The approval bar, the same promise as the web: a mail a connected app prepared waits here
 * until the person presses Send. Nothing in this file sends on its own.
 */
@Composable
fun ApprovalBar(onSent: () -> Unit = {}, modifier: Modifier = Modifier) {
    var state by remember { mutableStateOf(ApprovalState()) }
    val scope = rememberCoroutineScope()

    fun load() {
        scope.launch {
            try {
                val token = SessionKeeper.validToken()
                if (token.isBlank()) return@launch
                val list = MailRepository.approvals(token)
                val items = (0 until list.length()).mapNotNull { i ->
                    val item = list.optJSONObject(i) ?: return@mapNotNull null
                    PendingMail(
                        id = item.optString("id", ""),
                        to = item.optString("to", ""),
                        subject = item.optString("subject", "(No Subject)"),
                        body = item.optString("body", ""),
                        createdAt = item.optString("createdAt", ""),
                    )
                }
                state = state.copy(items = items, error = "")
            } catch (e: Exception) {
                state = state.copy(error = e.message ?: "")
            }
        }
    }

    LaunchedEffect(Unit) { load() }

    if (state.items.isEmpty()) return

    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
        state.items.forEach { item ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .background(Ey.Surface2, RoundedCornerShape(10.dp))
                    .padding(12.dp),
            ) {
                Text(item.subject, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = Ey.Text)
                Text(
                    "to " + item.to + " · prepared for you, not sent",
                    fontSize = 10.5.sp,
                    color = Ey.Text3,
                )
                Spacer(Modifier.height(6.dp))
                Text(item.body, fontSize = 11.5.sp, lineHeight = 16.sp, color = Ey.Text2, maxLines = 6)
                Spacer(Modifier.height(8.dp))
                Row {
                    SmallButton(text = "Send it", enabled = !state.working, onClick = {
                        scope.launch {
                            state = state.copy(working = true, error = "")
                            try {
                                MailRepository.decideApproval(SessionKeeper.validToken(), item.id, true)
                                state = state.copy(working = false)
                                onSent()
                                load()
                            } catch (e: Exception) {
                                state = state.copy(working = false, error = e.message ?: "Could not send it.")
                            }
                        }
                    })
                    Spacer(Modifier.height(0.dp))
                    SmallButton(text = "Throw away", enabled = !state.working, onClick = {
                        scope.launch {
                            state = state.copy(working = true, error = "")
                            try {
                                MailRepository.decideApproval(SessionKeeper.validToken(), item.id, false)
                                state = state.copy(working = false)
                                load()
                            } catch (e: Exception) {
                                state = state.copy(working = false, error = e.message ?: "Could not discard it.")
                            }
                        }
                    })
                }
            }
        }
        if (state.error.isNotBlank()) {
            Text(state.error, fontSize = 11.sp, color = Ey.Danger)
        }
    }
}
