package app.eyemail.authentication.signup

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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.eyemail.BuildConfig
import app.eyemail.Ey
import app.eyemail.authentication.Alert
import app.eyemail.authentication.BrandHeader
import app.eyemail.authentication.FooterCredit
import app.eyemail.authentication.LinkRow
import app.eyemail.authentication.PrimaryButton
import app.eyemail.authentication.indo.IndoSignInPage

/**
 * Creating an account is one door, not a form.
 *
 * The account itself is an Indo Account, made on their own page, so the password is typed
 * there and never in a screen we draw. The page opens inside the app, and the code it hands
 * back finishes the sign in the same way the sign in door does.
 */
@Composable
fun SignUpScreen(
    onSignIn: () -> Unit,
    onSignedIn: () -> Unit,
    viewModel: SignUpViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val signedIn by viewModel.signedIn.collectAsStateWithLifecycle()
    var openPage by remember { mutableStateOf(false) }

    LaunchedEffect(signedIn) {
        if (signedIn) {
            viewModel.consumeSignedIn()
            onSignedIn()
        }
    }

    if (openPage) {
        IndoSignInPage(
            kind = "personal",
            page = "signup",
            onCode = { code ->
                openPage = false
                viewModel.finishWithCode(code)
            },
            onBack = { openPage = false },
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 22.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 420.dp).fillMaxSize(),
            verticalArrangement = Arrangement.Top,
        ) {
            BrandHeader(
                title = "Create account",
                subtitle = "One account for Eyemail and every other Indoworkspace app.",
            )

            Spacer(Modifier.height(22.dp))

            Text(
                "Your Indo Account is your @${BuildConfig.DOMAIN_NAME} mailbox. You get 1 GB free, " +
                    "and you can add 2 GB more whenever you need it.",
                fontSize = 12.5.sp,
                color = Ey.Text2,
            )

            Spacer(Modifier.height(16.dp))
            Alert(state.error, isError = true)
            Spacer(Modifier.height(6.dp))

            PrimaryButton(
                text = if (state.busy) "Creating..." else "Create your Indo Account",
                loading = state.busy,
                enabled = !state.busy,
                onClick = { openPage = true },
            )

            Spacer(Modifier.height(18.dp))

            Text(
                "Already have one? Sign in from the sign in screen.",
                fontSize = 12.5.sp,
                color = Ey.Text2,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxSize(),
            )

            Spacer(Modifier.height(12.dp))

            LinkRow(
                prompt = "Already have an account?",
                action = "Sign in",
                onClick = onSignIn,
            )

            Spacer(Modifier.height(18.dp))
            FooterCredit()
        }
    }
}
