package app.eyemail.home.storage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.eyemail.Ey


/** Bytes as a person reads them: one decimal below ten megabytes, whole numbers above. */
private fun sizeLabel(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return when {
        // Seven small mails are a few kilobytes, and "0.0 MB" for real mail reads as broken.
        bytes < 1024L * 1024L -> "${(bytes / 1024L).coerceAtLeast(1L)} KB"
        mb < 10 -> String.format(java.util.Locale.US, "%.1f MB", mb)
        else -> "${Math.round(mb)} MB"
    }
}

/** The free plan meter, and the warning when it is full. Says the same words as the web. */
@Composable
fun StorageMeter(usedBytes: Long, limitBytes: Long, modifier: Modifier = Modifier) {
    val limitGb = (limitBytes / (1024 * 1024 * 1024)).coerceAtLeast(1)
    val pct = if (limitBytes > 0) (usedBytes.toFloat() / limitBytes).coerceIn(0f, 1f) else 0f

    Column(modifier = modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Storage", fontSize = 11.5.sp, color = Ey.Text2, modifier = Modifier.weight(1f))
            Text(
                "${sizeLabel(usedBytes)} / $limitGb GB",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                color = Ey.Text,
            )
        }
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .background(Ey.Surface2, RoundedCornerShape(4.dp)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(pct)
                    .height(7.dp)
                    .background(if (pct >= 1f) Ey.Danger else Ey.Accent, RoundedCornerShape(4.dp)),
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                // A paid plan says its own name; only a free mailbox is told about the 1 GB.
                if (limitGb > 1) "\u20B999 PLAN" else "FREE PLAN",
                fontSize = 9.5.sp,
                letterSpacing = 0.9.sp,
                fontWeight = FontWeight.SemiBold,
                color = Ey.Accent,
                modifier = Modifier
                    .background(Ey.AccentSoft, RoundedCornerShape(5.dp))
                    .padding(horizontal = 6.dp, vertical = 3.dp),
            )
            if (limitGb <= 1) {
                Spacer(Modifier.width(6.dp))
                Text("1 GB included", fontSize = 10.5.sp, color = Ey.Text3)
            }
        }
    }
}

/** The red strip that sits above the list when the mailbox cannot take more mail. */
@Composable
fun FullStorageBanner(usedBytes: Long, limitBytes: Long, modifier: Modifier = Modifier) {
    val limitGb = (limitBytes / (1024 * 1024 * 1024)).coerceAtLeast(1)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Ey.DangerSoft)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(
            "Free plan storage full - ${sizeLabel(usedBytes)} of $limitGb GB",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = Ey.Danger,
        )
        Text(
            "New mail will bounce until you free space. Empty Trash to get it back.",
            fontSize = 11.sp,
            color = Ey.Danger,
        )
    }
}
