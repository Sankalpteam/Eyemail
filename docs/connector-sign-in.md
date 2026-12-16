# The connector sign in — design note

The plan for the sign in a public listing needs, written before any code so the build is one
piece rather than a guess. Nothing here changes the address that works today.

## The rule that comes first

The old road stays exactly as it is.

| Road | Stays |
|---|---|
| `POST /mcp/<address>` | unchanged, answers the same, for every app connected today |
| `GET /mcp/<address>`, `OPTIONS`, `/debug` | unchanged |
| the fourteen tool names and their inputs | frozen |

The sign in is added beside it, on its own paths. An app already connected notices nothing.

## What a platform expects

A remote MCP server with authentication is read through two discovery documents and then the
usual OAuth dance.

| Path | Answers |
|---|---|
| `/.well-known/oauth-protected-resource` | which authorization server protects this resource |
| `/.well-known/oauth-authorization-server` | the endpoints below, and which grant types are allowed |
| `POST /mcp/oauth/register` | a client registers itself, and gets a client id |
| `GET /mcp/oauth/authorize` | the page a person sees, on our domain, asking to allow the app |
| `POST /mcp/oauth/token` | exchanges the code for a token, and refreshes it |
| `POST /mcp/oauth/revoke` | stops one token |

## The person's side

| Step | What they see |
|---|---|
| the app sends them to our authorize page | a page that names the app, the address it wants to read, and the fourteen things it may do |
| they sign in, if they are not already | the same sign in the mailbox uses, no second password |
| they press Allow | the page returns them to the app, and the app now has a token |
| later | the app appears in Settings, Connections, with a Revoke beside it, exactly as an address-based app does today |

A token is a token either way: the same list, the same Revoke, the same Regenerate that cuts
everything at once.

## What is stored

| Where | What |
|---|---|
| `mcp_oauth_clients/<client_id>` | the app's name, its redirect addresses, when it registered |
| `mcp_oauth_codes/<hash>` | the code, the person, the client, and a two minute life |
| `mcp_oauth_tokens/<hash>` | the token's hash, the person, the client, and a thirty day life |
| the token itself | never stored, only its hash, the same rule the address follows |

## The build, in order

| Step | Work | Risk to what works today |
|---|---|---|
| 1 | the two discovery documents, answering static shapes | none, new paths |
| 2 | register, with a redirect address that must be https | none |
| 3 | the authorize page, reusing the mailbox sign in | none, a new page |
| 4 | token and refresh, stored as hashes | none |
| 5 | `POST /mcp/<token>` accepts an OAuth token as well as an address | this is the one step that touches the old road, so it is tested against both before a push |
| 6 | revoke, and the Connections list showing the app's name | none |

Step 5 is the only one that can break today, and it is written so that an unknown token still
answers 401 with the same sentence as now.

## What is needed before step 1

- the host, `mcp.eyemail.in`, pointed at the service — a token is trusted through the domain it
  sits on, so this cannot be faked later
- a decision on how long a token lives before the person signs in again: thirty days is the
  proposal, and Revoke ends it sooner
- a decision on whether the authorize page may be skipped for an app the person has already
  allowed once: the proposal is yes, with the app still listed and revocable

## What this does not do

It does not make the connector appear in a directory by itself. The listing still needs the
identity verification, the connector page, the eight test cases and the video, and those are
in `connector-submission.md`.
