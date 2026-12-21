// One person, in one place.
//
// The card is written here, not in the page, so the list stays a list and this stays the
// only file that knows how a person's settings are laid out. Every button below belongs to
// exactly one section, and nothing sits loose at the bottom of the card.

const esc = (v) => String(v == null ? "" : v).replace(/[&<>"]/g, (c) => (
  { "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" }[c]
));

function size(n) {
  const v = Number(n || 0);
  if (v >= 1073741824) return (v / 1073741824).toFixed(2) + " GB";
  if (v >= 1048576) return (v / 1048576).toFixed(1) + " MB";
  if (v >= 1024) return (v / 1024).toFixed(1) + " KB";
  return v + " B";
}

const section = (title, body, note = "") => `
  <section class="ps">
    <h3>${esc(title)}</h3>
    ${body}
    ${note ? `<p class="muted ps-note">${esc(note)}</p>` : ""}
  </section>`;

export function personCard(container, person, api) {
  const a = esc(person.address);
  const suspended = person.status === "suspended";

  container.innerHTML = `<div class="card person">
    <div class="head">
      <div>
        <h2>${esc(person.address)}</h2>
        <p class="sub">${esc(person.role)} · ${esc(person.status)} · added ${esc(person.addedAt)}</p>
      </div>
      <button class="plain close" type="button" data-close="1" title="Close this person">
        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor"
          stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
          <path d="M6 15l6-6 6 6"/></svg>
        <span>Close</span>
      </button>
    </div>

    ${section("The mailbox", `
      <div class="ps-grid">
        <div><span class="muted">Space used</span><br><b>${size(person.usedBytes)}</b></div>
        <div><span class="muted">Role</span><br><b>${esc(person.role)}</b></div>
        <div><span class="muted">State</span><br><b>${esc(person.status)}</b></div>
      </div>
      <div class="ps-row">
        <button class="plain" type="button" data-state="${a}" data-to="${suspended ? "active" : "suspended"}">
          ${suspended ? "Switch this mailbox on" : "Suspend this mailbox"}</button>
      </div>`, "Suspending stops it sending and keeps its mail. Removing deletes both.")}

    ${section("Mail in and mail out", `
      <div class="ps-row">
        <button class="plain" type="button" data-dir="incoming" data-address="${a}" data-to="${person.incoming === false ? "true" : "false"}">
          ${person.incoming === false ? "Let mail in again" : "Stop mail coming in"}</button>
        <button class="plain" type="button" data-dir="outgoing" data-address="${a}" data-to="${person.outgoing === false ? "true" : "false"}">
          ${person.outgoing === false ? "Let mail go out again" : "Stop mail going out"}</button>
      </div>`, "Two switches, and they do not affect each other.")}

    ${section("Who they may write to", `
      <div class="ps-row">
        <select id="scope-${a}" class="ps-input">
          <option value="anyone">Anyone</option>
          <option value="internal">Only inside the company</option>
        </select>
        <input id="outsideLimit-${a}" class="ps-input" placeholder="outside mails a day" />
        <button class="plain accent" type="button" data-policy="${a}">Save this policy</button>
      </div>
      <p class="muted" id="policyState-${a}"></p>`)}

    ${section("A second address for them", `
      <div class="ps-row">
        <input id="alias-${a}" class="ps-input" placeholder="accounts" />
        <button class="plain accent" type="button" data-alias="${a}">Add the address</button>
      </div>
      <p class="muted" id="aliases-${a}">Reading…</p>`)}

    ${section("Out of office reply", `
      <div class="ps-row">
        <input id="vacation-${a}" class="ps-input" placeholder="I am away, back on Monday." />
        <input id="vacationUntil-${a}" class="ps-input ps-date" placeholder="2026-12-31" />
        <button class="plain accent" type="button" data-vacation="${a}">Switch it on</button>
        <button class="plain" type="button" data-vacation-off="${a}">Switch it off</button>
      </div>
      <p class="muted" id="vacationState-${a}"></p>`)}

    ${section("Signature", `
      <div class="ps-row">
        <input id="sig-${a}" class="ps-input" placeholder="Ravi · Sankalpa · +91 98xxx xxxxx" />
        <button class="plain accent" type="button" data-signature="${a}">Save the signature</button>
      </div>
      <p class="muted" id="sigState-${a}"></p>`, "Every mail this person sends ends with it.")}

    ${section("Password", `
      <div class="ps-row">
        <button class="plain accent" type="button" data-reset="${a}">Send them a password reset</button>
      </div>`, "Their password is theirs. The link goes to them, never to you.")}

    ${section("What has happened", `
      <div id="activity-${a}"><p class="muted">Reading their activity…</p></div>`, "Times and counts only. Never a subject, never a body.")}

    ${section("Remove", `
      <div class="ps-row">
        <button class="plain danger" type="button" data-remove="${a}">Remove this person</button>
      </div>`, "This deletes their mail with them. It cannot be undone.")}
  </div>`;

  loadSignature(person.address, api);
  loadPolicy(person.address, api);
  loadAliases(person.address, api);
  loadVacation(person.address, api);
  loadActivity(person.address, api);
  container.scrollIntoView({ block: "nearest", behavior: "smooth" });
}

async function loadSignature(address, api) {
  const box = document.getElementById(`sigState-${address}`);
  if (!box) return;
  try {
    const res = await fetch(`${api.backend}/api/orgs/members/${encodeURIComponent(address)}/signature`, {
      headers: { Authorization: `Bearer ${await api.token()}` },
    });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(data.detail || "Could not read the signature.");
    const field = document.getElementById(`sig-${address}`);
    if (field) field.value = data.text || "";
    box.textContent = data.text ? "In place." : "No signature yet.";
  } catch (err) {
    box.textContent = err.message || "Could not read the signature.";
  }
}

async function loadPolicy(address, api) {
  const box = document.getElementById(`policyState-${address}`);
  if (!box) return;
  try {
    const res = await fetch(`${api.backend}/api/orgs/members/${encodeURIComponent(address)}/policy`, {
      headers: { Authorization: `Bearer ${await api.token()}` },
    });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(data.detail || "Could not read the policy.");
    const sel = document.getElementById(`scope-${address}`);
    if (sel) sel.value = data.scope || "anyone";
    const lim = document.getElementById(`outsideLimit-${address}`);
    if (lim && data.outsideLimit) lim.value = data.outsideLimit;
    box.textContent = (data.scope === "internal"
      ? "They may write only inside the company."
      : "They may write to anyone.") + (data.outsideLimit ? ` ${data.outsideLimit} outside mails a day.` : "");
  } catch (err) {
    box.textContent = err.message || "Could not read the policy.";
  }
}

async function loadAliases(address, api) {
  const box = document.getElementById(`aliases-${address}`);
  if (!box) return;
  try {
    const res = await fetch(`${api.backend}/api/orgs/members/${encodeURIComponent(address)}/aliases`, {
      headers: { Authorization: `Bearer ${await api.token()}` },
    });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(data.detail || "Could not read the second addresses.");
    const rows = (data.aliases || []).map((x) => `<span class="ps-chip"><code>${esc(x.address)}</code>
      <button class="plain danger" type="button" data-drop-alias="${esc(x.address)}" data-of="${esc(address)}">Remove</button></span>`).join("");
    box.innerHTML = rows || "No second address. Mail to any second address you add lands in this mailbox.";
  } catch (err) {
    box.textContent = err.message || "Could not read the second addresses.";
  }
}

async function loadVacation(address, api) {
  const box = document.getElementById(`vacationState-${address}`);
  if (!box) return;
  try {
    const res = await fetch(`${api.backend}/api/orgs/members/${encodeURIComponent(address)}/vacation`, {
      headers: { Authorization: `Bearer ${await api.token()}` },
    });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(data.detail || "Could not read the reply.");
    box.textContent = data.on
      ? `On. Anyone who writes gets: ${data.message || "I am away right now."}${data.until ? " Back on " + data.until + "." : ""}`
      : "Off. Nobody gets an automatic reply.";
  } catch (err) {
    box.textContent = err.message || "Could not read the reply.";
  }
}

async function loadActivity(address, api) {
  const box = document.getElementById(`activity-${address}`);
  if (!box) return;
  try {
    const res = await fetch(`${api.backend}/api/orgs/members/${encodeURIComponent(address)}/activity`, {
      headers: { Authorization: `Bearer ${await api.token()}` },
    });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(data.detail || "Could not read the activity.");
    const today = data.today || {};
    const rows = (data.recent || []).slice(0, 8).map((e) =>
      `<li>${esc(e.kind)}${e.detail ? " · " + esc(e.detail) : ""} <span class="muted">${esc(String(e.at).slice(0, 16).replace("T", " "))}</span></li>`).join("");
    box.innerHTML = `
      <div class="ps-grid">
        <div><span class="muted">In today</span><br><b>${esc(today.received || 0)}</b></div>
        <div><span class="muted">Out today</span><br><b>${esc(today.sent || 0)}</b></div>
        <div><span class="muted">Last sign in</span><br><b>${data.lastSignIn ? esc(String(data.lastSignIn).slice(0, 16).replace("T", " ")) : "not seen"}</b></div>
      </div>
      ${rows ? `<ul class="ps-events">${rows}</ul>` : ""}`;
  } catch (err) {
    box.innerHTML = `<span class="err">${esc(err.message || "Could not read the activity.")}</span>`;
  }
}
