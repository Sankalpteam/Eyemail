package app.eyemail.settings.account

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.eyemail.Ey
import app.eyemail.settings.SectionTitle
import app.eyemail.settings.SettingRow
import app.eyemail.settings.SmallButton

/**
 * Account, as the web shows it: the address, and one door to Indo Account.
 *
 * The name, the recovery mail and the password are changed in Indo Account, so none of
 * them is edited here; a second place to change them is a second place to get it wrong.
 */
@Composable
fun AccountSection(
    state: AccountState,
    onOpenIndoAccount: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth().padding(14.dp)) {
        SectionTitle("Account")

        SettingRow("Eyemail address", "Your address is also your account id") {
            Text(
                text = state.email.ifBlank { "-" },
                fontSize = 11.5.sp,
                color = Ey.Text2,
                fontFamily = FontFamily.Monospace,
            )
        }

        SettingRow(
            "Manage your Indo Account",
            "Your name, recovery mail and password are changed there",
        ) {
            SmallButton("Open", onClick = onOpenIndoAccount)
        }
    }
}
