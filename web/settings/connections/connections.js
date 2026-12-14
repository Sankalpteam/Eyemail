// Connections: the screen inside the settings window, the same shape as every other
// section. The markup lives here so the mailbox file stays a mailbox file; the settings
// window only hands over a place to draw it.
import { BACKEND_URL } from "../../firebase-config.js";

let wired = false;
let currentUser = null;
let els = {};

function esc(text) {
  return String(text == null ? "" : text)
    .replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;").replace(/'/g, "&#39;");
}

/** Draw the section once into the place the settings window gives it. */
export function mount(root, user) {
  currentUser = user;
  if (!wired) {
    root.innerHTML = `
      <p class="setnote" style="margin-top:0">
        An assistant you already use can read this mailbox and prepare mail, after you give it
        an address here. Each app gets its own address, and revoking one cuts only that one.
      </p>
      <div id="connList" class="conn-list"><p class="setnote">Reading…</p></div>
      <div class="conn-row">
        <input id="connName" type="text" placeholder="Name of the app, e.g. ChatGPT" />
        <button type="button" class="tb" id="connAdd">Make an address</button>
      </div>
      <div id="connNew"></div>
      <p class="setnote">
        The address is shown once. It is not stored anywhere it could be read back, so keep it,
        and make a new one if it is lost.
      </p>`;

    els = {
      list: root.querySelector("#connList"),
      name: root.querySelector("#connName"),
      add: root.querySelector("#connAdd"),
      fresh: root.querySelector("#connNew"),
    };
    els.add.addEventListener("click", create);
    wired = true;
  }
  load();
}

async function token() {
  return currentUser.getIdToken();
}

async function load() {
  els.list.innerHTML = `<p class="setnote">Reading…</p>`;
  try {
    const res = await fetch(`${BACKEND_URL}/api/mcp/apps`, {
      headers: { Authorization: `Bearer ${await token()}` },
    });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(data.detail || "Could not read the connected apps");

    const apps = data.apps || [];
    if (!apps.length) {
      els.list.innerHTML = `<p class="setnote">No app is connected. Nothing can read this mailbox but you.</p>`;
      return;
    }
    els.list.innerHTML = apps.map((a) => {
      const when = String(a.createdAt || "").slice(0, 10);
      const used = a.uses
        ? `used ${a.uses} time${a.uses === 1 ? "" : "s"}` +
          (a.lastUsedAt ? `, last ${esc(String(a.lastUsedAt).slice(0, 16).replace("T", " "))}` : "")
        : `connected ${esc(when)}, not used yet`;
      return `<div class="conn-app">
        <div class="conn-meta"><b>${esc(a.name)}</b><span>${used}</span></div>
        <button type="button" class="tb" data-revoke="${esc(a.id)}">Revoke</button>
      </div>`;
    }).join("");
    els.list.querySelectorAll("[data-revoke]").forEach((b) =>
      b.addEventListener("click", () => revoke(b.dataset.revoke, b)));
  } catch (err) {
    els.list.innerHTML = `<div class="alert">${esc(err.message)}</div>`;
  }
}

async function revoke(appId, btn) {
  btn.disabled = true;
  btn.textContent = "Revoking…";
  try {
    const res = await fetch(`${BACKEND_URL}/api/mcp/apps/${encodeURIComponent(appId)}/revoke`, {
      method: "POST",
      headers: { Authorization: `Bearer ${await token()}` },
    });
    if (!res.ok) {
      const data = await res.json().catch(() => ({}));
      throw new Error(data.detail || "Could not revoke that app");
    }
    load();
  } catch (err) {
    btn.disabled = false;
    btn.textContent = "Revoke";
    els.fresh.innerHTML = `<div class="alert">${esc(err.message)}</div>`;
  }
}

async function create() {
  els.add.disabled = true;
  els.add.textContent = "Making…";
  els.fresh.innerHTML = "";
  try {
    const res = await fetch(`${BACKEND_URL}/api/mcp/apps`, {
      method: "POST",
      headers: { "Content-Type": "application/json", Authorization: `Bearer ${await token()}` },
      body: JSON.stringify({ name: els.name.value.trim() }),
    });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(data.detail || "Could not make an address");

    els.fresh.innerHTML = `
      <div class="conn-new">
        <b>Address for ${esc(data.name)}</b>
        <div class="conn-address" id="connAddress">${esc(data.address)}</div>
        <button type="button" class="tb" id="connCopy">Copy</button>
      </div>`;
    els.fresh.querySelector("#connCopy").addEventListener("click", async () => {
      try {
        await navigator.clipboard.writeText(data.address);
        els.fresh.querySelector("#connCopy").textContent = "Copied";
      } catch (_) {
        els.fresh.querySelector("#connCopy").textContent = "Select and copy";
      }
    });
    els.name.value = "";
    load();
  } catch (err) {
    els.fresh.innerHTML = `<div class="alert">${esc(err.message)}</div>`;
  } finally {
    els.add.disabled = false;
    els.add.textContent = "Make an address";
  }
}
