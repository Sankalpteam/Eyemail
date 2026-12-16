package app.eyemail.home

/**
 * A mail a notification asked to open, waiting for the mailbox to be drawn.
 *
 * The tap can arrive before the list is loaded, so the id is kept here rather than lost.
 */
object PendingOpen {
    var mailId: String = ""
}
