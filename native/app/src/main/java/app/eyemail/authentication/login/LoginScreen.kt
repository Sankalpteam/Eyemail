package app.eyemail.authentication.login

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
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
import app.eyemail.authentication.TermsBox
import app.eyemail.authentication.indo.IndoSignInPage

/**
 * Sign in. Two doors, one above the other: the personal mailbox and the business mailbox.
 *
 * Both open the Indo Account page inside the app, so the password is typed on their own
 * page and the person never leaves the app. The admin panel stays in a browser; it has no
 * door here.
 */
@Composable
fun LoginScreen(
    onSignup: () -> Unit,
    onForgot: (String) -> Unit,
    onSignedIn: () -> Unit,
    viewModel: LoginViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    // A legal page opened from the box. Null shows the form.
    var openPage by remember { mutableStateOf<Pair<String, String>?>(null) }
    // The side whose Indo Account page is open, or null while the form is showing.
    var indoKind by remember { mutableStateOf<String?>(null) }

    val signedIn by viewModel.signedIn.collectAsStateWithLifecycle()

    LaunchedEffect(signedIn) {
        if (signedIn) {
            viewModel.consumeSignedIn()
            onSignedIn()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.reset()
    }

    val page = openPage
    if (page != null) {
        Column(
            modifier = Modifier.fillMaxSize().background(Ey.Bg),
        ) {
            app.eyemail.authentication.PageHeader(title = page.second, onBack = { openPage = null })
            androidx.compose.foundation.layout.Box(
                modifier = Modifier.weight(1f),
            ) {
                app.eyemail.settings.WebPageView(
                    url = page.first + "?inapp=1",
                    title = page.second,
                    onBack = { openPage = null },
                )
            }
        }
        return
    }

    val openKind = indoKind
    if (openKind != null) {
        IndoSignInPage(
            kind = openKind,
            onCode = { code ->
                indoKind = null
                viewModel.signInWithCode(code)
            },
            onBack = { indoKind = null },
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxSize(),
            verticalArrangement = Arrangement.Top,
        ) {
            BrandHeader(
                title = "Sign in",
                subtitle = "Choose the mailbox you want, then sign in with your Indo Account.",
            )

            Spacer(Modifier.height(22.dp))

            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                KindButton(
                    label = "Personal mail",
                    selected = state.kind == "personal",
                    enabled = !state.busy,
                    onClick = { viewModel.onKind("personal") },
                    modifier = Modifier.weight(1f),
                )
                KindButton(
                    label = "Business mail",
                    selected = state.kind == "business",
                    enabled = !state.busy,
                    onClick = { viewModel.onKind("business") },
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(16.dp))

            Text(
                if (state.kind == "business")
                    "Your mailbox is created by your company's admin. Sign in with your Indo Account to open it."
                else "Your mailbox lives on @${BuildConfig.DOMAIN_NAME}. Sign in with your Indo Account to open it.",
                fontSize = 12.5.sp,
                color = Ey.Text2,
            )

            Spacer(Modifier.height(16.dp))
            Alert(state.error, isError = true)

            Spacer(Modifier.height(6.dp))

            // The box sits right above the button, so the last thing to do is visible.
            TermsBox(
                checked = state.agreed,
                onChange = viewModel::onAgree,
                onOpenTerms = { openPage = app.eyemail.settings.terms_of_use.TermsOfUsePage.URL to "Terms of Use" },
                onOpenPrivacy = { openPage = app.eyemail.settings.privacy_policy.PrivacyPolicyPage.URL to "Privacy Policy" },
            )

            Spacer(Modifier.height(10.dp))

            PrimaryButton(
                text = if (state.busy) "Signing in..." else "Sign in",
                loading = state.busy,
                enabled = state.canSubmit,
                onClick = { indoKind = state.kind },
            )

            if (state.error.isNotBlank()) {
                TextButton(onClick = viewModel::startOver) {
                    Text("Start again", fontSize = 12.5.sp, color = Ey.Accent)
                }
            }

            Spacer(Modifier.height(18.dp))

            LinkRow(
                prompt = "New here?",
                action = "Create your Indo Account",
                onClick = onSignup,
            )

            Spacer(Modifier.height(18.dp))
            FooterCredit()
        }
    }
}

/** One of the two doors. The chosen one is filled, the other is only outlined. */
@Composable
private fun KindButton(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val background = if (selected) Ey.Accent else Ey.Surface
    val ink = if (selected) androidx.compose.ui.graphics.Color.White else Ey.Text
    Text(
        text = label,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        color = ink,
        modifier = modifier
            .background(background, androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 12.dp),
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
    )
}
