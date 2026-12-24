package app.eyemail.business.billing

/** What the Billing page is showing at this moment. */
data class BillingState(
    val plan: String = "free",
    val endsAt: String = "",
    val configured: Boolean = false,
    val busy: Boolean = false,
    val error: String = "",
) {
    /** The plan, in the words the rail and the web use. */
    val label: String
        get() = when (plan.lowercase()) {
            "basic" -> "₹49 PLAN"
            "business" -> "₹99 PLAN"
            else -> "FREE PLAN"
        }

    val note: String
        get() = if (configured) {
            "Paying for a bigger plan is one payment. The plan changes the moment the payment is confirmed."
        } else {
            "Payments are not switched on yet, so the buttons do nothing today."
        }
}
