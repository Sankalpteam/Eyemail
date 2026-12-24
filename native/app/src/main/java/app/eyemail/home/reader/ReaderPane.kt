package app.eyemail.home.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Forward
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.automirrored.outlined.ReplyAll
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Report
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.eyemail.Ey
import app.eyemail.home.Mail
import app.eyemail.home.initials
import app.eyemail.home.parseIso

/** One mail, read the way the web reader shows it: who, when, then the body. */
@Composable
fun ReaderPane(
    mail: Mail,
    folderTitle: String,
    onBack: () -> Unit,
    onStar: () -> Unit,
    onTrash: () -> Unit,
    onSpam: () -> Unit,
    onReply: () -> Unit,
    onReplyAll: () -> Unit,
    onForward: () -> Unit,
    onLabel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Ey.Surface)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Ey.Surface2)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconChip(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack)
            Text(
                folderTitle,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = Ey.Text3,
                modifier = Modifier.padding(start = 2.dp),
            )
            IconChip(
                icon = if (mail.starred) Icons.Filled.Star else Icons.Outlined.StarBorder,
                label = if (mail.starred) "Starred" else "Star",
                tint = if (mail.starred) Ey.Text else Ey.Text2,
                onClick = onStar,
            )
            IconChip(
                icon = Icons.Outlined.Report,
                label = "Spam",
                onClick = onSpam,
            )
            IconChip(
                icon = Icons.Outlined.Delete,
                label = "Trash",
                onClick = onTrash,
            )
            IconChip(
                icon = Icons.Outlined.Print,
                label = "Print",
                onClick = { MailPrinter.print(context, mail) },
            )
            IconChip(
                icon = Icons.AutoMirrored.Outlined.Reply,
                label = "Reply",
                onClick = onReply,
            )
            IconChip(
                icon = Icons.AutoMirrored.Outlined.ReplyAll,
                label = "Reply all",
                onClick = onReplyAll,
            )
            IconChip(
                icon = Icons.AutoMirrored.Outlined.Forward,
                label = "Forward",
                onClick = onForward,
            )
            IconChip(
                icon = Icons.Outlined.Label,
                label = "Label",
                onClick = onLabel,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 14.dp),
        ) {
            Text(
                mail.subject.ifBlank { "(no subject)" },
                fontSize = 21.sp,
                lineHeight = 27.sp,
                letterSpacing = (-0.5).sp,
                fontWeight = FontWeight.Bold,
                color = Ey.Text,
            )
            Spacer(Modifier.height(12.dp))

            // Who it is from, the way our own app draws a row: square avatar, name, time.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Ey.Surface2, RoundedCornerShape(12.dp))
                    .border(1.dp, Ey.Border, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(Ey.Accent, RoundedCornerShape(9.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        initials(mail.fromName.ifBlank { mail.from }),
                        color = androidx.compose.ui.graphics.Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        mail.fromName.ifBlank { mail.from },
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Ey.Text,
                    )
                    Text(mail.from, fontSize = 11.5.sp, color = Ey.Text2)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "TO  ${mail.to}",
                        fontSize = 10.5.sp,
                        color = Ey.Text3,
                        maxLines = 1,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(longDate(mail.createdAt), fontSize = 10.5.sp, color = Ey.Text3)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Star",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (mail.starred) Ey.Accent else Ey.Text3,
                        modifier = Modifier
                            .clickable(onClick = onStar)
                            .padding(4.dp),
                    )
                }
            }

            if (mail.labels.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    mail.labels.forEach { name ->
                        Text(
                            name,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Ey.Accent,
                            modifier = Modifier
                                .background(Ey.AccentSoft, RoundedCornerShape(99.dp))
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            // Files this mail carries. Each one saves to the phone when tapped.
            if (mail.attachments.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    mail.attachments.forEach { file ->
                        var saving by remember { mutableStateOf(false) }
                        val scope = androidx.compose.runtime.rememberCoroutineScope()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Ey.Surface2, RoundedCornerShape(10.dp))
                                .clickable(enabled = !saving) {
                                    saving = true
                                    scope.launch {
                                        try {
                                            val token = app.eyemail.authentication.SessionKeeper.validToken()
                                            val bytes = app.eyemail.home.MailRepository
                                                .downloadAttachment(token, file.key)
                                            saveToDownloads(context, file.name, bytes)
                                            android.widget.Toast.makeText(
                                                context,
                                                "${file.name} saved to Downloads",
                                                android.widget.Toast.LENGTH_SHORT,
                                            ).show()
                                        } catch (e: Exception) {
                                            android.widget.Toast.makeText(
                                                context,
                                                e.message ?: "That file could not be opened.",
                                                android.widget.Toast.LENGTH_SHORT,
                                            ).show()
                                        } finally {
                                            saving = false
                                        }
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                file.name,
                                fontSize = 12.sp,
                                color = Ey.Text,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                            )
                            Text(
                                if (saving) "Saving…" else "${Math.max(1, file.size / 1024)} KB",
                                fontSize = 11.sp,
                                color = Ey.Text3,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // The mail itself, on white, in our type. Light, never dark.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Ey.Surface, RoundedCornerShape(12.dp))
                    .border(1.dp, Ey.Border, RoundedCornerShape(12.dp))
                    .padding(16.dp),
            ) {
                val body = MailHtml.toText(mail.body, Ey.Accent)
                if (body.text.isBlank()) {
                    Text(mail.snippet, fontSize = 13.5.sp, lineHeight = 22.sp, color = Ey.Text2)
                } else {
                    // A link in a mail must open, otherwise it is only blue words.
                    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
                    androidx.compose.foundation.text.ClickableText(
                        text = body,
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 13.5.sp,
                            lineHeight = 22.sp,
                            color = Ey.Text,
                        ),
                        onClick = { offset ->
                            body.getStringAnnotations("url", offset, offset).firstOrNull()
                                ?.item
                                ?.let { url ->
                                    // Only what a browser or a mail app can take, never a
                                    // made up scheme from a stranger.
                                    val safe = url.trim()
                                    if (safe.startsWith("http://") || safe.startsWith("https://") ||
                                        safe.startsWith("mailto:")
                                    ) {
                                        runCatching { uriHandler.openUri(safe) }
                                    }
                                }
                        },
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Ey.AccentSoft, RoundedCornerShape(12.dp))
                    .clickable(onClick = onReply)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Reply to ${mail.fromName.ifBlank { mail.from }}",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Ey.Accent,
                )
            }
            Spacer(Modifier.height(40.dp))
        }
    }
}

/** The web writes a full readable date in the reader, so the app does the same. */
internal fun longDate(iso: String): String {
    val parsed = parseIso(iso) ?: return iso
    return java.text.SimpleDateFormat("d MMM yyyy, HH:mm", java.util.Locale.getDefault()).format(parsed)
}

/** The arrow form of a chip, for Back, the way the web draws it. */
@Composable
private fun IconChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: androidx.compose.ui.graphics.Color = Ey.Text2,
) {
    Box(
        modifier = Modifier
            .background(Ey.Surface, RoundedCornerShape(9.dp))
            .border(1.dp, Ey.Border, RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.width(18.dp),
        )
    }
}

@Composable
private fun ActionChip(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .background(Ey.Surface, RoundedCornerShape(8.dp))
            .border(1.dp, Ey.Border, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
    ) {
        Text(text, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = Ey.Text2)
    }
}

/** Save one file where the phone's own Files app can find it. */
private fun saveToDownloads(context: android.content.Context, name: String, bytes: ByteArray) {
    val safe = name.ifBlank { "file" }
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
        val values = android.content.ContentValues().apply {
            put(android.provider.MediaStore.Downloads.DISPLAY_NAME, safe)
            put(android.provider.MediaStore.Downloads.MIME_TYPE, "application/octet-stream")
            put(android.provider.MediaStore.Downloads.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw IllegalStateException("Could not save the file.")
        resolver.openOutputStream(uri)?.use { it.write(bytes) }
        values.clear()
        values.put(android.provider.MediaStore.Downloads.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
    } else {
        val dir = context.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
        java.io.File(dir, safe).writeBytes(bytes)
    }
}
