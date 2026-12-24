package app.eyemail.settings.storage

data class StorageState(
    val usedBytes: Long = 0,
    val limitBytes: Long = 1L shl 30,
    // "free", "plus" (the Rs 99 personal plan) or a business plan name.
    val plan: String = "free",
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

    /** The label the web shows above the meter, so both sides say the same thing. */
    val planWord: String
        get() = when (plan.lowercase()) {
            "free" -> "Free plan storage"
            "plus" -> "₹99 plan storage"
            "basic" -> "Basic plan storage"
            "business" -> "Business plan storage"
            else -> "Storage"
        }

    /** A paid plan needs no "Set up now": the row is only there to sell it once. */
    val canBuy: Boolean get() = plan.equals("free", ignoreCase = true)

    val percent: Float get() = if (limitBytes > 0) (usedBytes.toFloat() / limitBytes) else 0f
}
