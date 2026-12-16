package app.eyemail.home.reader

import android.content.Context
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import android.webkit.WebViewClient
import app.eyemail.home.Mail

/**
 * Printing a mail on the phone.
 *
 * The system prints a WebView, so the mail is written into one page of simple HTML and handed
 * over. Only the mail goes on the paper: the app's buttons and colours are not part of it.
 */
object MailPrinter {

    fun print(context: Context, mail: Mail) {
        val html = page(mail)
        val view = WebView(context).apply {
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String?) {
                    val manager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                        ?: return
                    val adapter = view.createPrintDocumentAdapter(
                        (mail.subject.ifBlank { "Eyemail mail" }).take(40),
                    )
                    manager.print(
                        mail.subject.ifBlank { "Eyemail mail" },
                        adapter,
                        PrintAttributes.Builder()
                            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                            .build(),
                    )
                }
            }
            loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
        }
    }

    /** The one page the system prints. Plain, black on white, no app chrome. */
    private fun page(mail: Mail): String {
        val from = if (mail.fromName.isBlank()) mail.from else "${mail.fromName} <${mail.from}>"
        val body = mail.body
            .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            .replace("\n", "<br>")
        return """
            <!DOCTYPE html><html><head><meta charset="utf-8">
            <style>
              body{font:13px/1.55 -apple-system,Roboto,sans-serif;color:#111;margin:18px}
              h1{font-size:16px;margin:0 0 10px}
              .meta{font-size:12px;color:#444;margin:0 0 14px}
              .meta b{color:#111}
              .body{border-top:1px solid #ddd;padding-top:12px;white-space:normal}
              a{color:#111}
            </style></head><body>
              <h1>${esc(mail.subject.ifBlank { "(no subject)" })}</h1>
              <p class="meta"><b>From</b> ${esc(from)}<br>
                 <b>To</b> ${esc(mail.to)}<br>
                 <b>Date</b> ${esc(longDate(mail.createdAt))}</p>
              <div class="body">$body</div>
            </body></html>
        """.trimIndent()
    }

    private fun esc(text: String): String = text
        .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
}
