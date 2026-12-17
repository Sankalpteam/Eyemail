# Play Store: the data safety answers, and the listing text

Written from what the code actually stores, so the form can be filled without guessing. Every
line below was checked against the app and the server, not from memory.

## What the app collects

| Data type | Collected | Shared | Purpose | Notes |
|---|---|---|---|---|
| Email address | yes | no | account, sign in | the mailbox address is the account id |
| Name | yes | no | shown on mail the person sends | typed at signup, changeable |
| Recovery email address | yes | no | password reset | a different address, given by the person |
| Password | yes, handled by Firebase | no | sign in | never stored by our own server |
| Emails in the mailbox: sender, recipients, subject, body | yes | no | the service itself | this is the product, not analytics |
| Contacts the person saves | yes | no | typing a name instead of an address | created when a mail is sent |
| Phone notification token | yes | no | telling the phone a mail arrived | removed on sign out |
| Approximate usage: storage used, mails sent today | yes | no | plan limits and abuse prevention | kept up to seven days for counters |
| Crash and diagnostic data | no | no | not collected | there is no crash SDK in the app |

Nothing is collected for advertising, nothing is sold, and no advertising identifier is read.

## Security answers

| Question | Answer |
|---|---|
| is data encrypted in transit | yes, https only. The app has no cleartext traffic |
| can a person ask for their data to be deleted | yes. Delete account inside the app, and the page at /delete-account/ explains the same for the web |
| is data deleted when the account is deleted | yes: mail, drafts, contacts, labels, connector tokens and the phone token |

## Permissions, and why each one is asked

| Permission | Why |
|---|---|
| INTERNET | the mailbox is a server service |
| POST_NOTIFICATIONS | the person asked for mail alerts; asked only when they turn alerts on |

There is no location, no camera, no microphone, no contacts permission and no storage
permission. The contacts list lives on the account, not in the phone's address book.

## The listing text

Short description, under eighty characters:

> Email on your own name, with a mailbox that works on the web and the phone.

Full description:

> Eyemail gives you an address on eyemail.in, one mailbox for your own mail and your work.
> Read, reply and search on the web or on the phone. One gigabyte of storage is free, with no
> card, and paid plans add space and a domain you already own.
>
> Mail arrives through Cloudflare and is kept in your own mailbox. There are no ads, and
> nothing in your mail is read to build a profile.
>
> The mailbox also connects to an assistant you already use, with your permission and one
> address that you can stop at any time.

## What is still needed before submitting

| Item | Who |
|---|---|
| the four signing secrets in the repository | you |
| this form filled in the console | you, using the tables above |
| two phone screenshots and a feature graphic | you, from the running app |
| the privacy policy URL, which is already published | done |
