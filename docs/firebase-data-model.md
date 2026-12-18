# What lives where, in one page

The database has seven top level nodes. Six of them are shared machinery, and only one holds
a person's mail. Nothing about a mailbox is written twice.

## The seven nodes

| Node | What it is | Who writes it |
|---|---|---|
| `users/` | one entry per mailbox. This is the account: name, recovery, plan, storage, mail, contacts, labels, settings | signup, the app |
| `addresses/` | one line per address, saying which account it belongs to. Receiving reads this | signup, add address |
| `usernames/` | the name, so two people cannot take the same one | signup |
| `domains/` | who owns a domain, and whether it is verified | business only |
| `mcp_tokens/` | the connector address of each account | connections |
| `mcp_oauth_clients/`, `mcp_oauth_codes/`, `mcp_oauth_log/`, `mcp_oauth_tokens/` | the connector's sign in: which app, which code, which token. Nothing to do with mail | the connector |
| `pending/` | a signup in progress: the code, before an account exists | signup |

`mcp_oauth_*` are four nodes of one feature. They could sit under `mcp/oauth/` later; today
they are flat, and that is cosmetic.

## A personal account, in full

Address `yash@eyemail.in`, Firebase uid `U1`.

```
users/yash,eyemail,in/          <- the key is the address with the dot written as a comma
  name: "Yashwanth"
  email: "yash@eyemail.in"
  accountType: "personal"
  recoveryEmail: "you@gmail.com"
  recoveryVerified: true
  plan: "free"
  storageUsedBytes: 512
  storageLimitBytes: 1073741824
  createdAt: "2026-12-18T..."
  addresses/
    work@eyemail,in: { address: "work@eyemail.in", kind: "alias", domain: "eyemail.in" }
  contacts/
    bank@hdfc,in: { email: "bank@hdfc.in", name: "bank" }
  labels/
  mcp/link: "https://eyemail-backend.onrender.com/mcp/eym_..."

addresses/yash,eyemail,in: { address: "yash@eyemail.in", uid: "U1", kind: "mailbox", domain: "eyemail.in" }
addresses/work,eyemail,in: { address: "work@eyemail.in", uid: "U1", kind: "alias",  domain: "eyemail.in" }
usernames/yash: "U1"

Firestore users/U1/emails/<mailId>: the mail itself, as today
```

A personal account has no `domains/` node, and no billing. The server refuses both.

## A business account, in full

Owner `boss@acme.in`, employee `ravi@acme.in`.

```
users/boss,acme,in/
  accountType: "business"
  plan: "basic"
  orgId: "acme"
  ...

users/ravi,acme,in/             <- the employee, an account of their own
  accountType: "business"
  plan: "basic"                 <- their own space, not the owner's
  orgId: "acme"
  ...

orgs/acme/
  owner: "boss@acme.in"
  domain: "acme.in"
  plan: "basic"
  seatsAllowed: 5
  seatsUsed: 2
  createdAt: ...
  members/
    boss@acme,in: { role: "owner",    status: "active", storageUsedBytes: ... }
    ravi@acme,in: { role: "employee", status: "active", storageUsedBytes: ... }

domains/acme,in: { ownerUid: "U-boss", verified: true, provider: "ses", dnsRecords: [...] }
```

Three rules hold this together:

1. The mail of the employee is under `users/ravi,acme,in/` and nowhere else, so the owner's
   account cannot read it, and no screen has to check a permission to keep it private.
2. The org holds a list of members and a domain. It holds no mail.
3. `addresses/` is the only place receiving looks, so a mail for `ravi@acme.in` reaches the
   employee and a mail for `boss@acme.in` reaches the owner.

## What is not allowed

| Case | Answer |
|---|---|
| a personal account with a domain | refused by the server |
| a personal address on someone else's domain | refused. Only `eyemail.in` |
| two accounts claiming one address | refused by `addresses/` |
| an employee whose mail the owner can read | impossible, the mail is not under the org |
| one storage pool for a team | not used. Each seat has its own, so one heavy user cannot starve the rest |
