package app.eyemail.home.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.eyemail.Ey
import app.eyemail.home.Attachment
import app.eyemail.authentication.Alert
import app.eyemail.authentication.PrimaryButton
import app.eyemail.settings.SettingsStore

/** New mail. Send goes through the backend, the same call the web composer makes. */
@Composable
fun ComposePane(
    initialTo: String = "",
    initialSubject: String = "",
    initialBody: String = "",
    initialCc: List<String> = emptyList(),
    initialBcc: List<String> = emptyList(),
    onSend: (to: String, subject: String, body: String, cc: List<String>, bcc: List<String>, fromAddress: String, attachments: List<Attachment>) -> Unit,
    onCancel: () -> Unit,
    error: String = "",
    busy: Boolean = false,
    contacts: List<Pair<String, String>> = emptyList(),
    addresses: List<Pair<String, String>> = emptyList(),
    modifier: Modifier = Modifier,
) {
    val undoSeconds = SettingsStore.undoSeconds()

    // Files already uploaded for this mail. The upload happens the moment one is chosen, so
    // Send is never a long wait, and the server keeps the file under this account's prefix.
    var files by remember { mutableStateOf(listOf<Attachment>()) }
    var attaching by remember { mutableStateOf(false) }
    var attachNote by remember { mutableStateOf("") }
    val pickerScope = androidx.compose.runtime.rememberCoroutineScope()
    val pickerContext = androidx.compose.ui.platform.LocalContext.current
    val filePicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        attaching = true
        attachNote = "Uploading…"
        pickerScope.launch {
            val token = app.eyemail.authentication.SessionKeeper.validToken()
            val added = mutableListOf<Attachment>()
            for (uri in uris) {
                try {
                    val resolver = pickerContext.contentResolver
                    val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: continue
                    val mime = resolver.getType(uri) ?: "application/octet-stream"
                    val name = queryFileName(resolver, uri) ?: "file"
                    added += app.eyemail.home.MailRepository.uploadAttachment(token, name, bytes, mime)
                } catch (e: Exception) {
                    attachNote = e.message ?: "That file could not be added."
                }
            }
            files = files + added
            attaching = false
            if (added.isNotEmpty()) attachNote = "${files.size} file(s), up to 25 MB together"
            pickerScope.launch { }
        }
    }
    var waiting by remember { mutableStateOf(0) }

    val context = androidx.compose.ui.platform.LocalContext.current
    // A new mail starts from whatever was left half written; a reply or a draft starts from
    // what it was opened with.
    val kept = remember {
        if (initialTo.isBlank() && initialSubject.isBlank() && initialBody.isBlank()) {
            ComposeDraftStore.load(context)
        } else {
            null
        }
    }

    var to by remember { mutableStateOf(kept?.to ?: initialTo) }
    var cc by remember { mutableStateOf(kept?.cc ?: initialCc.joinToString(", ")) }
    var bcc by remember { mutableStateOf(kept?.bcc ?: initialBcc.joinToString(", ")) }
    var fromAddress by remember { mutableStateOf(addresses.firstOrNull()?.first ?: "") }
    var subject by remember { mutableStateOf(kept?.subject ?: initialSubject) }
    // The signature is added when the mail is sent, never into the box. Putting it in
    // the box made an empty mail look written, so Send was enabled with nothing to say.
    var body by remember { mutableStateOf(kept?.body ?: initialBody) }
    val signature = remember { SettingsStore.signature() }

    fun withSignature(text: String): String =
        if (signature.isBlank() || text.contains(signature)) text else "$text\n\n$signature"

    // Saved a moment after the typing stops, so a closed app costs nothing.
    LaunchedEffect(to, cc, subject, body, waiting) {
        if (waiting > 0) return@LaunchedEffect
        kotlinx.coroutines.delay(800)
        ComposeDraftStore.save(context, ComposeDraftStore.Draft(to, cc, bcc, subject, body))
    }

    LaunchedEffect(waiting) {
        if (waiting <= 0) return@LaunchedEffect
        kotlinx.coroutines.delay(1000)
        waiting -= 1
        if (waiting == 0) ComposeDraftStore.clear(context)
        if (waiting == 0) onSend(
            to.trim(),
            subject.trim(),
            withSignature(body),
            cc.split(",", ";").map { it.trim() }.filter { it.contains("@") },
            bcc.split(",", ";").map { it.trim() }.filter { it.contains("@") },
            fromAddress,
            files,
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .background(Ey.Surface)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text("New mail", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Ey.Text)
        Spacer(Modifier.height(14.dp))

        if (addresses.size > 1) {
            var chosenFrom by remember { mutableStateOf(addresses.first().first) }
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
            ) {
                addresses.take(3).forEach { (address, _) ->
                    app.eyemail.settings.SmallButton(
                        text = address,
                        onClick = { chosenFrom = address },
                        enabled = chosenFrom != address,
                    )
                }
            }
            // Kept where the send can read it.
            fromAddress = chosenFrom
        }

        ComposeField("To", to, { to = it }, "name@example.com", KeyboardType.Email, ImeAction.Next)
        // What the account already knows, offered as you type a name.
        val matches = contacts.filter { (name, email) ->
            val typed = to.trim().lowercase()
            to.count { it == '@' } == 0 && (typed.isBlank() ||
                name.lowercase().contains(typed) || email.lowercase().contains(typed))
        }.take(4)
        if (matches.isNotEmpty()) {
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
            ) {
                matches.forEach { (name, email) ->
                    app.eyemail.settings.SmallButton(
                        text = if (name.isBlank()) email else name,
                        onClick = { to = email },
                        enabled = !busy,
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        ComposeField("Cc", cc, { cc = it }, "comma separated, optional", KeyboardType.Email, ImeAction.Next)
        Spacer(Modifier.height(10.dp))
        ComposeField("Bcc", bcc, { bcc = it }, "comma separated, optional", KeyboardType.Email, ImeAction.Next)
        Spacer(Modifier.height(10.dp))
        ComposeField("Subject", subject, { subject = it }, "Subject", KeyboardType.Text, ImeAction.Next)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = body,
            onValueChange = { body = it },
            placeholder = { Text("Write your message...", fontSize = 13.5.sp, color = Ey.Text3) },
            shape = androidx.compose.foundation.shape.RoundedCornerShape(11.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Ey.Accent,
                unfocusedBorderColor = Ey.BorderStrong,
                focusedContainerColor = Ey.Surface,
                unfocusedContainerColor = Ey.Surface,
            ),
            modifier = Modifier.fillMaxWidth().height(220.dp),
        )

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            app.eyemail.settings.SmallButton(
                text = if (attaching) "Uploading…" else "Attach files",
                onClick = { filePicker.launch("*/*") },
                enabled = !attaching && !busy,
            )
            if (attachNote.isNotBlank()) {
                Text(attachNote, fontSize = 11.sp, color = Ey.Text3)
            }
        }
        files.forEachIndexed { index, file ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                Text(
                    file.name,
                    fontSize = 12.sp,
                    color = Ey.Text,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
                Text("${Math.max(1, file.size / 1024)} KB", fontSize = 11.sp, color = Ey.Text3)
                app.eyemail.settings.SmallButton(
                    text = "Remove",
                    onClick = { files = files.filterIndexed { i, _ -> i != index } },
                    enabled = !busy,
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Alert(error, isError = true)
        Spacer(Modifier.height(12.dp))

        if (waiting > 0) {
            // Undo send, the same wait the web gives: the mail has not left yet.
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text(
                    "Sending in ${waiting}s",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Ey.Text2,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { waiting = 0 }) {
                    Text("Undo", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Ey.Accent)
                }
            }
        } else {
            PrimaryButton(
                text = if (busy) "Sending..." else "Send",
                loading = busy,
                enabled = to.contains("@") && subject.isNotBlank() && body.isNotBlank() && !busy,
                onClick = {
                    if (undoSeconds <= 0) {
                        onSend(
                            to.trim(),
                            subject.trim(),
                            withSignature(body),
                            cc.split(",", ";").map { it.trim() }.filter { it.contains("@") },
                            bcc.split(",", ";").map { it.trim() }.filter { it.contains("@") },
                            fromAddress,
                            files,
                        )
                    } else {
                        waiting = undoSeconds
                    }
                },
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = onCancel, enabled = !busy && waiting == 0) {
                Text("Cancel", fontSize = 12.5.sp, color = Ey.Text3)
            }
        }
    }
}

@Composable
private fun ComposeField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    keyboard: KeyboardType,
    ime: ImeAction,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Ey.Text2)
        Spacer(Modifier.height(4.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            placeholder = { Text(placeholder, fontSize = 13.sp, color = Ey.Text3) },
            keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = ime),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(11.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Ey.Accent,
                unfocusedBorderColor = Ey.BorderStrong,
                focusedContainerColor = Ey.Surface,
                unfocusedContainerColor = Ey.Surface,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** The name the picker shows for a file, so the person sees what they attached. */
private fun queryFileName(resolver: android.content.ContentResolver, uri: android.net.Uri): String? {
    return try {
        resolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    } catch (_: Exception) {
        null
    }
}
