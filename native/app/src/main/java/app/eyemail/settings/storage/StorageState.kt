package app.eyemail.settings.storage

data class StorageState(
    val usedBytes: Long = 0,
    val limitBytes: Long = 1L shl 30,
) {
    /** Under ten megabytes a whole number would read as zero, so it keeps one decimal. */
    val usedLabel: String
        get() {
            val mb = usedBytes / (1024.0 * 1024.0)
            return when {
                usedBytes < 1024L * 1024L -> "${(usedBytes / 1024L).coerceAtLeast(1L)} KB"
                mb < 10 -> String.format(java.util.Locale.US, "%.1f MB", mb)
                else -> "${Math.round(mb)} MB"
            }
        }
    val limitGb: Long get() = (limitBytes / (1024 * 1024 * 1024)).coerceAtLeast(1)
    val percent: Float get() = if (limitBytes > 0) (usedBytes.toFloat() / limitBytes) else 0f
}
