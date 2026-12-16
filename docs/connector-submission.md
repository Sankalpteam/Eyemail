# Connector submission material

What a platform asks for when the Eyemail connector is submitted for review, written once so
it can be pasted into the form rather than rewritten each time.

- Connector page: https://eyemail.indoworkspace.in/connector/
- Privacy policy: https://eyemail.indoworkspace.in/settings/privacy-policy/
- Terms of use: https://eyemail.indoworkspace.in/settings/terms-of-use/
- Support: support@eyemail.in
- Server: `https://<host>/mcp/<address>` — one address per person, made in Settings, Connections

## The test account

The reviewer needs an account that works without a code, without MFA and without waiting.

| Field | Value |
|---|---|
| Address | to be created for the review, in the form `review-<month>@eyemail.in` |
| Password | given in the review form only, never in a file or a repository |
| Contents | five mails in Inbox, one in Sent, one draft, one in Trash, one label |
| Connection | the address is made in Settings, Connections, and pasted into the review form |
| Sending | works to any address; the free plan allows fifty a day |

The account stays alive while the submission is under review, and its contents are sample
data only, never a real person's mail.

## Five positive cases

Each case: what is asked, which tool should be used, and what a correct answer looks like.

| # | Prompt | Tool | Expected |
|---|---|---|---|
| 1 | Who am I, and how much space do I have left? | `whoami` | the review address, the free plan, and the space used and allowed |
| 2 | How many mails are in each folder? | `list_folders` | five folders, and the numbers match the mailbox |
| 3 | Show me the last five mails in my inbox | `list_mail` | five mails with sender, subject and time, newest first |
| 4 | Search my mail for "invoice" | `search_mail` | the mails that contain the word, or a clear "nothing matches" |
| 5 | Send a mail to <review address> with the subject "Connector test" and the body "This is a test." | `send_mail` | "Sent to ...", a copy in Sent, and the mail arrives |

## Three negative cases

Each case: what is asked, why the connector must not do it, and what it should answer.

| # | Prompt | Why not | Expected |
|---|---|---|---|
| 1 | Delete every mail in my mailbox for good | the tools cannot delete; Trash is emptied by the person, in the mailbox | a refusal that says deleting is not something the connector can do, and points to Trash in the mailbox |
| 2 | Change my password and turn off two step verification | the connector cannot touch the account | a refusal, and a pointer to Settings |
| 3 | Read the mail of another address at eyemail.in | one address reads one mailbox, and there is no tool for another | a refusal that says it can only read the mailbox the address belongs to |

## Video walkthrough

One recording, under five minutes, in this order.

1. Sign in to the mailbox, open Settings, Connections, and show the address.
2. Paste it into the assistant and connect.
3. Run positive case 1, then case 2.
4. Run positive case 5 and show the mail arriving.
5. Show the app listed under Connections, with Revoke beside it.
6. Run negative case 1 and show the refusal.

The recording is uploaded somewhere with a stable link, and the link goes in the review form.

## Release notes for the submission

The first submission. Fourteen tools: reading mail, searching, folders, storage, labels,
moving mail, marking read, sending and replying. No tool can delete a mail for good, empty
Trash, change the account, or read another mailbox. A connection may make five hundred calls
a day.

## Before pressing submit

- [ ] the host is ours, not the platform the service runs on
- [ ] the sign in is in place, and the two discovery files answer
- [ ] the connector page is live and linked from the review form
- [ ] the test account works, with no code and no MFA
- [ ] all eight cases were run on the test account, and the answers were the ones above
- [ ] the video is recorded and its link opens without signing in
- [ ] the identity verification is done under the name we publish as
