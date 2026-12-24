package app.eyemail.authentication.forgot

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.eyemail.Ey
import app.eyemail.authentication.Alert
import app.eyemail.authentication.BrandHeader
import app.eyemail.authentication.FooterCredit
import app.eyemail.authentication.PrimaryButton
import app.eyemail.authentication.indo.IndoSignInPage

/**
 * Getting a password back happens on the Indo Account page, inside the app.
 *
 * The old form mailed a reset link from here. The account lives in Indo Account now, so the
 * reset has to be theirs, or the password would change in one place and not the other.
 */
@Composable
fun ForgotPasswordScreen(
    initialEmail: String = "",
    onBack: () -> Unit,
    viewModel: ForgotPasswordViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var openPage by remember { mutableStateOf(false) }

    if (openPage) {
        IndoSignInPage(
            kind = "personal",
            page = "forgot",
            onCode = { openPage = false },
            onBack = { openPage = false },
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Ey.Bg)
            .statusBarsPadding()
            .padding(horizontal = 22.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 420.dp).fillMaxSize(),
            verticalArrangement = Arrangement.Top,
        ) {
            BrandHeader(
                title = "Forgot password",
                subtitle = "The password belongs to your Indo Account.",
            )

            Spacer(Modifier.height(22.dp))

            Text(
                "Open your Indo Account to set a new password. It is the same password you use " +
                    "for every Indoworkspace app, so it changes once and everywhere.",
                fontSize = 12.5.sp,
                color = Ey.Text2,
            )

            Spacer(Modifier.height(16.dp))
            Alert(state.error, isError = true)
            Spacer(Modifier.height(6.dp))

            PrimaryButton(
                text = "Open Indo Account",
                loading = state.busy,
                enabled = !state.busy,
                onClick = { openPage = true },
            )

            Spacer(Modifier.height(18.dp))
            FooterCredit()
        }
    }
}
