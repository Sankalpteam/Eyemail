// Connections: the page a person opens from Settings to give an app an address, and to
// take it back. All of it in this folder, so the mailbox file does not grow another screen.
import { auth, BACKEND_URL } from "../../firebase-config.js";
import { onAuthStateChanged } from "https://www.gstatic.com/firebasejs/10.12.2/firebase-auth.js";

const listEl = document.getElementById("connList");
const toolsEl = document.getElementById("connTools");
const nameEl = document.getElementById("connName");
const addBtn = document.getElementById("connAdd");
const newEl = document.getElementById("connNew");

// The phone opens this page inside the app's own frame, where the header is drawn for it.
if (new URLSearchParams(location.search).get("inapp") === "1") {
  document.body.classList.add("inapp");
}

let currentUser = null;

function esc(text) {
  return String(text == null ? "" : text)
    .replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;").replace(/'/g, "&#39;");
}

function say(message) {
  const el = document.createElement("div");
  el.className = "alert";
  el.textContent = message;
  newEl.appendChild(el);
  setTimeout(() => el.remove(), 5000);
}

async function token() {
  return currentUser.getIdToken();
}

async function load() {
  listEl.innerHTML = `<p class="muted">Reading…</p>`;
  try {
    const res = await fetch(`${BACKEND_URL}/api/mcp/apps`, {
      headers: { Authorization: `Bearer ${await token()}` },
    });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(data.detail || "Could not read the connected apps");

    const apps = data.apps || [];
    if (!apps.length) {
      listEl.innerHTML = `<p class="muted">No app is connected. Nothing can read this mailbox but you.</p>`;
    } else {
      listEl.innerHTML = apps.map((a) => {
        const when = String(a.createdAt || "").slice(0, 10);
        const used = a.uses
          ? `used ${a.uses} time${a.uses === 1 ? "" : "s"}` +
            (a.lastUsedAt ? `, last ${esc(String(a.lastUsedAt).slice(0, 16).replace("T", " "))}` : "")
          : `connected ${esc(when)}, not used yet`;
        return `<div class="app">
          <div class="meta"><b>${esc(a.name)}</b><span>${used}</span></div>
          <button type="button" data-revoke="${esc(a.id)}">Revoke</button>
        </div>`;
      }).join("");
      listEl.querySelectorAll("[data-revoke]").forEach((b) =>
        b.addEventListener("click", () => revoke(b.dataset.revoke, b)));
    }

    const tools = data.availableTools || [];
    toolsEl.innerHTML = tools.length
      ? tools.map((t) => `<li>${esc(t.replace(/_/g, " "))}</li>`).join("")
      : `<li>Nothing at the moment.</li>`;
  } catch (err) {
    listEl.innerHTML = `<p class="alert">${esc(err.message)}</p>`;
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
    await load();
  } catch (err) {
    btn.disabled = false;
    btn.textContent = "Revoke";
    say(err.message);
  }
}

addBtn.addEventListener("click", async () => {
  addBtn.disabled = true;
  addBtn.textContent = "Making…";
  newEl.innerHTML = "";
  try {
    const res = await fetch(`${BACKEND_URL}/api/mcp/apps`, {
      method: "POST",
      headers: { "Content-Type": "application/json", Authorization: `Bearer ${await token()}` },
      body: JSON.stringify({ name: nameEl.value.trim() }),
    });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(data.detail || "Could not make an address");

    newEl.innerHTML = `
      <b style="font-size:13.5px">Address for ${esc(data.name)}</b>
      <div class="address" id="connAddress">${esc(data.address)}</div>
      <button type="button" id="connCopy">Copy address</button>`;
    document.getElementById("connCopy").addEventListener("click", async () => {
      try {
        await navigator.clipboard.writeText(data.address);
        say("Copied.");
      } catch (_) {
        say("Select the address above and copy it.");
      }
    });
    nameEl.value = "";
    await load();
  } catch (err) {
    say(err.message);
  } finally {
    addBtn.disabled = false;
    addBtn.textContent = "Make an address";
  }
});

onAuthStateChanged(auth, (user) => {
  if (!user) {
    window.location.href = "../../auth/login.html";
    return;
  }
  currentUser = user;
  load();
});
