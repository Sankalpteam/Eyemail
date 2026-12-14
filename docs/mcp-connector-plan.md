# Eyemail connector plan (MCP)

This file is the plan, kept in the repository so it is not remembered from a chat. Update it
in place; do not keep a second copy anywhere.

## What we are building

An MCP server that lets an assistant — ChatGPT, Claude, Gemini — read and send a person's
Eyemail mail, with the person's permission, and nothing else.

Two layers, and both are needed:

1. **The server.** One address per person, six tools, an approve screen.
2. **The directory listing.** Each platform has its own review. The same server address is
   submitted to each; nothing in the server changes between them.

## The tools, first set

Six. Each one is a single file, and that is deliberate: adding a tool means adding one file
and touching nothing else.

| Tool | What it does | Consent |
|---|---|---|
| `list_mail` | latest mail in a folder: sender, subject, time, unread | read |
| `search_mail` | find mail by words, sender or date | read |
| `read_mail` | one mail in full | read |
| `list_folders` | folder and label names with counts | read |
| `storage_status` | space used and the limit, in words | read |
| `send_mail` | send one mail, only after the person approves the draft | read + send |

Deliberately absent from the first set: delete, empty Trash, move, mark read, labels,
contacts, settings, and **account deletion, which never becomes a tool at all** — a connected
app must not be able to close someone's mailbox.

## Later sets, and why they wait

| Set | Tools | Condition before it ships |
|---|---|---|
| Tidy up | `mark_read`, `move_mail`, `label_mail`, `list_labels` | a month of real use by real people |
| Replies | `reply_mail`, `forward_mail`, `list_contacts` | after the tidy up set |
| Destructive | `delete_mail`, `empty_trash`, `delete_draft` | its own consent, and a second confirm |

Sixteen tools is a complete mailbox. Above that we are adding risk, not capability.

## Files

| File | Holds |
|---|---|
| `mcp/server.py` | starts the server, lists the tools it finds; no tool logic |
| `mcp/auth.py` | who is calling, and what they may do |
| `mcp/oauth.py` | the approve screen and the tokens |
| `mcp/tools/__init__.py` | finds every tool file and hands the list to the server |
| `mcp/tools/<tool>.py` | one tool: name, description, inputs, work |

The rule: `server.py` and `auth.py` do not change when a tool is added.

## What the person sees

Settings, a new section called **Connections**: the personal connector address, a copy
button, the apps currently connected, and revoke beside each. The same section, the same
words, on the web and in the app. Without it nobody can see who is reading their mail.

## Order of work

1. Server and the six tools, tested with a Gemini custom tool — the quickest way to see a
   real assistant call real mail.
2. The Connections section, web then app.
3. The approve screen and tokens.
4. Submit the same address to one platform for review; learn from that review before the
   second.

## Decisions still open

- Which platform is submitted first.
- Whether a connected app reads every folder, or the inbox only, by default.
- Whether `send_mail` sends immediately after approval or holds for a few seconds with undo.

## Legal pages

The Terms, Privacy and Data and Privacy pages must name connected apps and what they may
read before the first submission, not after.
