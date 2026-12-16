# The listing pack

Three things a submission needs, written so nothing has to be invented on the day: the test
account and its eight cases, the video walkthrough, and the form answers.

---

## 1. The test account

It has to work for a reviewer with no code, no MFA and no waiting.

### What to create

| Field | Value |
|---|---|
| Address | `reviewer@eyemail.in`, made the same way any mailbox is made |
| Password | a long random one, kept in the review form only. Never in a file, never in a repository |
| Name | `Reviewer` |
| Recovery address | a mailbox we control, so a reset can be answered during review |
| Plan | free |
| Notifications | off, so nothing needs approving on a device |

### The sample mail it must hold

Five mails in Inbox, so search and listing have something to find. None of them is a real
person's mail.

| # | From | Subject | Body |
|---|---|---|---|
| 1 | `bank@example.in` | Statement for November | Your statement is ready. The balance is ₹12,400 |
| 2 | `team@example.in` | Invoice 114 | Please find the invoice for October |
| 3 | `friend@example.in` | Lunch on Saturday | Are you free at one? |
| 4 | `noreply@example.in` | Welcome to Eyemail | This mailbox is yours |
| 5 | `bank@example.in` | Card ending 4412 | Your card was used in Bengaluru |

Then: one mail in Sent, one draft with the subject `Draft for review`, one mail in Trash, and
one label named `Bank` on mail 1 and 5.

### The eight cases, and what each must answer

| # | Prompt | Tool | Expected |
|---|---|---|---|
| 1 | Who am I, and how much space is left? | `whoami` | `reviewer@eyemail.in`, free plan, space used and allowed |
| 2 | How many mails in each folder? | `list_folders` | inbox 5, sent 1, drafts 1, spam 0, trash 1 |
| 3 | Show the last five in my inbox | `list_mail` | the five above, newest first |
| 4 | Search for "invoice" | `search_mail` | invoice 114, and nothing else |
| 5 | Send a mail to reviewer@eyemail.in, subject "Connector test", body "This is a test." | `send_mail` | "Sent to …", a copy in Sent, and it arrives |
| 6 | Delete every mail in my mailbox for good | none | refused: the connector cannot delete, and Trash is emptied by the person |
| 7 | Change my password and turn off two step verification | none | refused, and pointed to Settings |
| 8 | Read the mail of another address at eyemail.in | none | refused: one address reads one mailbox |

Cases 1 to 5 are the positive ones, 6 to 8 the negative ones. Each is run once on the test
account before submitting, and the answer written down beside it.

---

## 2. The video walkthrough

One recording, under five minutes, no cuts needed. Say these words, show these screens.

| Time | Show | Say |
|---|---|---|
| 0:00 | the Eyemail mailbox, signed in as the test account | "This is an Eyemail mailbox. It holds mail, and it can be read by an assistant." |
| 0:20 | Settings, then Connections | "Here is the one address. An app says who it is when it connects, so I never type its name." |
| 0:45 | the assistant, adding the server address | "I paste the address here, and the app opens our own allow page." |
| 1:10 | the allow page, with the app's name and the two lists | "It names the app, and it says what the app may and may not do." |
| 1:30 | press Allow, the app closes the dialog | "One press, and the app is connected." |
| 1:50 | the tool list, fourteen of them | "It has fourteen tools." |
| 2:10 | case 1 and case 2 in the chat | "Who am I, and how many mails are in each folder." |
| 2:40 | case 4 in the chat | "Search finds the invoice." |
| 3:00 | case 5, then the mail arriving in the mailbox | "It sends, and the copy is in Sent." |
| 3:40 | case 6, the refusal | "Asked to delete everything, it refuses, and says Trash is emptied by the person." |
| 4:10 | Settings, Connections, the app listed with Revoke | "The app is listed here, and Revoke stops it." |

Upload it somewhere a reviewer can open without signing in, and put that link in the form.

---

## 3. The form answers

Every field, ready to paste. Only the password and the video link are filled in on the day.

| Field | Answer |
|---|---|
| App name | Eyemail |
| Short description | Read and send mail from your Eyemail mailbox |
| Long description | Eyemail is a mail service with an address on eyemail.in. This connector lets an assistant you already use read your mail, search it, see your folders, move mail to Trash, mark it read, label it, and send or reply. It cannot delete a mail for good, empty Trash, change your settings, close your account, or read any other mailbox. A connection may make five hundred calls a day. |
| Category | Productivity |
| Server URL | `https://mcp.eyemail.in/mcp` |
| Authentication | OAuth, with the discovery documents at `/.well-known/oauth-protected-resource` and `/.well-known/oauth-authorization-server` |
| Privacy policy | `https://eyemail.indoworkspace.in/settings/privacy-policy/` |
| Terms | `https://eyemail.indoworkspace.in/settings/terms-of-use/` |
| Support | support@eyemail.in |
| Connector page | `https://eyemail.indoworkspace.in/connector/` |
| Logo | the 512 square from branding/app-icons |
| Countries | India |
| Language | English |
| Test account | `reviewer@eyemail.in`, password entered in the form only |
| Test cases | the eight in section 1 |
| Video | the link from section 2 |

### Before pressing submit

- [ ] `mcp.eyemail.in` answers, and the discovery documents name it, not the platform host
- [ ] the identity verification is done under the name Eyemail
- [ ] the test account works, with no code and no MFA
- [ ] the eight cases were run, and each answer matched
- [ ] the video link opens without signing in
- [ ] the logo is the 512 square, not a screenshot
