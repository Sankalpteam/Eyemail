package app.eyemail.settings.billing

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.eyemail.Ey
import app.eyemail.settings.SmallButton

/**
 * Billing, the same three plans as the website.
 *
 * The button asks the server for a payment and opens the provider's page. Until the keys are
 * on the server, the answer is that payments are not switched on, and this page says so
 * rather than leaving a button that cannot work.
 */
@Composable
fun BillingSection(
    state: BillingState,
    onBuy: (String) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Text("Now", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Ey.Text3)
        Text(
            if (state.endsAt.isBlank()) state.label else "${state.label}, until ${state.endsAt.take(10)}",
            fontSize = 13.5.sp,
            color = Ey.Text,
            modifier = Modifier.padding(top = 2.dp),
        )
        Spacer(Modifier.height(14.dp))

        PlanRow("Free", "1 GB, 50 outside mails a day, 20 recipients a message")
        PlanRow("₹49 a month", "2 GB, 150 outside mails a day, 30 recipients a message",
            onBuy = { onBuy("basic") }, enabled = !state.busy && state.configured)
        PlanRow("₹99 a month", "5 GB, 500 outside mails a day, your own domain",
            onBuy = { onBuy("business") }, enabled = !state.busy && state.configured)

        Text(
            if (state.error.isNotBlank()) state.error else state.note,
            fontSize = 11.5.sp,
            color = if (state.error.isNotBlank()) Ey.Danger else Ey.Text3,
            modifier = Modifier.padding(top = 12.dp),
        )
    }
}

@Composable
private fun PlanRow(
    title: String,
    detail: String,
    onBuy: (() -> Unit)? = null,
    enabled: Boolean = false,
) {
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = Ey.Text,
                modifier = Modifier.weight(1f))
            if (onBuy != null) {
                SmallButton(text = if (enabled) "Set up now" else "Set up now", enabled = enabled, onClick = onBuy)
            }
        }
        Text(detail, fontSize = 12.sp, color = Ey.Text2, modifier = Modifier.padding(top = 2.dp))
    }
}
