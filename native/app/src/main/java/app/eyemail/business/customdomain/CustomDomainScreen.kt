package app.eyemail.business.customdomain

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.eyemail.Ey
import app.eyemail.authentication.AuthSessionStore
import app.eyemail.authentication.SessionKeeper
import app.eyemail.home.MailRepository
import kotlinx.coroutines.launch
import org.json.JSONArray

/**
 * Custom domain, the same screen as the web.
 *
 * The records come from the server, not from this file: a hard coded record here was the
 * wrong record the moment the server changed, and a person would have typed it into their
 * DNS with confidence. The check button asks the server to look the domain up, so a
 * domain is only called verified when DNS actually says so.
 */
@Composable
fun CustomDomainScreen(modifier: Modifier = Modifier) {
    var domain by remember { mutableStateOf("") }
    var records by remember { mutableStateOf<List<Triple<String, String, String>>>(emptyList()) }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var verified by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf<List<Triple<String, Boolean, List<Triple<String, String, String>>>>>(emptyList()) }
    val scope = rememberCoroutineScope()

    fun loadSaved() {
        scope.launch {
            try {
                val rows = app.eyemail.home.MailRepository.domains(SessionKeeper.validToken())
                saved = rows.map { row ->
                    val name = row.optString("domain", "")
                    val ok = row.optBoolean("verified", false)
                    Triple(name, ok, readRecords(row.optJSONArray("dnsRecords")))
                }
            } catch (e: Exception) {
                saved = emptyList()
            }
        }
    }

    androidx.compose.runtime.LaunchedEffect(Unit) { loadSaved() }

    fun run(check: Boolean) {
        if (domain.isBlank() || busy) return
        busy = true
        status = if (check) "Looking up the records..." else "Asking the server for the records..."
        scope.launch {
            try {
                val token = SessionKeeper.validToken()
                if (token.isBlank() || AuthSessionStore.uid().isNullOrBlank()) {
                    status = "Sign in again."
                    return@launch
                }
                val data = MailRepository.domain(token, domain.trim(), check)
                val list = if (check) data.optJSONArray("dnsRecords") else
                    data.optJSONObject("domainInfo")?.optJSONArray("dnsRecords")
                records = readRecords(list)
                if (!check) {
                    loadSaved()
                    status = "Add these records at your DNS provider, then press Check records."
                } else {
                    verified = data.optBoolean("verified", false)
                    status = if (verified) {
                        "Verified. Mail from this mailbox leaves as ${domain.trim()}."
                    } else {
                        val missing = data.optJSONArray("missing")
                        "Still missing: " + joinList(missing) + ". DNS can take a few minutes."
                    }
                }
            } catch (e: Exception) {
                status = e.message ?: "Could not reach the server."
            } finally {
                busy = false
            }
        }
    }

    Column(modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("Custom domain", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Ey.Text)
        Spacer(Modifier.height(6.dp))
        Text(
            "Add a domain you already own. The server gives you the records, checks them, and " +
                "then your mail leaves as your own name.",
            fontSize = 12.5.sp,
            lineHeight = 18.sp,
            color = Ey.Text2,
        )
        Spacer(Modifier.height(12.dp))

        if (saved.isNotEmpty()) {
            saved.forEach { (name, ok, savedRecords) ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                        .background(Ey.Surface2, RoundedCornerShape(10.dp))
                        .clickable {
                            domain = name
                            records = savedRecords
                            verified = ok
                            status = if (ok) "$name is verified." else "$name is waiting for its records."
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text(name, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = Ey.Text)
                    Text(
                        if (ok) "verified" else "waiting for DNS",
                        fontSize = 10.5.sp,
                        color = if (ok) Ey.Accent else Ey.Text3,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        OutlinedTextField(
            value = domain,
            onValueChange = { domain = it },
            label = { Text("yourdomain.in", fontSize = 12.sp) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            Action("Get records", enabled = !busy) { run(false) }
            androidx.compose.foundation.layout.Spacer(Modifier.width(8.dp))
            Action("Check records", enabled = !busy && records.isNotEmpty()) { run(true) }
            androidx.compose.foundation.layout.Spacer(Modifier.width(8.dp))
            Action("Remove", enabled = !busy && domain.isNotBlank()) {
                scope.launch {
                    busy = true
                    status = ""
                    try {
                        app.eyemail.home.MailRepository.removeDomain(
                            app.eyemail.authentication.SessionKeeper.validToken(),
                            domain.trim().lowercase(),
                        )
                        records = emptyList()
                        verified = false
                        status = "${'$'}{domain.trim().lowercase()} removed. Mail to it stops arriving."
                        domain = ""
                    } catch (e: Exception) {
                        status = e.message ?: "Could not remove the domain."
                    } finally {
                        busy = false
                    }
                }
            }
        }

        if (status.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(
                status,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                color = if (verified) Ey.Text2 else Ey.Text3,
            )
        }

        records.forEach { (kind, host, value) ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .background(Ey.Surface2, RoundedCornerShape(10.dp))
                    .padding(12.dp),
            ) {
                Text("$kind · $host", fontSize = 9.5.sp, letterSpacing = 1.sp, color = Ey.Accent, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(value, fontSize = 11.5.sp, color = Ey.Text2)
            }
        }

        if (records.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(
                "Nothing here is called verified until DNS says so.",
                fontSize = 11.sp,
                color = Ey.Text3,
            )
        }
    }
}

@Composable
private fun Action(text: String, enabled: Boolean, onClick: () -> Unit) {
    Text(
        text,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = if (enabled) Ey.Accent else Ey.Text3,
        modifier = Modifier
            .background(Ey.Surface2, RoundedCornerShape(9.dp))
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 12.dp, vertical = 9.dp),
    )
}

private fun readRecords(list: JSONArray?): List<Triple<String, String, String>> {
    if (list == null) return emptyList()
    val out = mutableListOf<Triple<String, String, String>>()
    for (i in 0 until list.length()) {
        val item = list.optJSONObject(i) ?: continue
        out.add(
            Triple(
                item.optString("type", ""),
                item.optString("host", "@"),
                item.optString("value", ""),
            ),
        )
    }
    return out
}

private fun joinList(list: JSONArray?): String {
    if (list == null) return "the records"
    val parts = mutableListOf<String>()
    for (i in 0 until list.length()) parts.add(list.optString(i, ""))
    return if (parts.isEmpty()) "the records" else parts.joinToString(", ")
}
