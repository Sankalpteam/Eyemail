// Connections: one address per person, and the apps that have used it.
//
// The person never types an app's name. The app says who it is when it connects, and the
// server writes that down, so the list is a record rather than a guess.
import { BACKEND_URL } from "../../firebase-config.js";

let wired = false;
let currentUser = null;
let els = {};

function esc(text) {
  return String(text == null ? "" : text)
    .replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;").replace(/'/g, "&#39;");
}

export function mount(root, user) {
  currentUser = user;
  if (!wired) {
    root.innerHTML = `
      <p class="setnote" style="margin-top:0">
        This is the one address you give to an assistant. Anything you connect with it can read
        this mailbox and prepare mail. Regenerating the address disconnects everything at once.
      </p>
      <div id="connAddressBox"><p class="setnote">Reading…</p></div>
      <div id="connList" class="conn-list"></div>
      <div class="conn-switch" id="connSwitchRow">
        <div class="conn-meta">
          <b>Send without asking</b>
          <span id="connSwitchNote">A mail an app prepares goes at once.</span>
        </div>
        <button type="button" class="tb" id="connSwitch">On</button>
      </div>

      <h3 style="margin:16px 0 6px">What a connected app can do</h3>
      <ul id="connTools" class="conn-tools"><li>Reading the list…</li></ul>
      <p class="setnote">
        Nothing else. It cannot delete mail, empty Trash, change your settings or close your
        account, and a mail it prepares waits for you to press Send.
      </p>`;
    els = {
      box: root.querySelector("#connAddressBox"),
      list: root.querySelector("#connList"),
    };
    wired = true;
  }
  load();
}

async function token() {
  return currentUser.getIdToken();
}

async function load() {
  els.box.innerHTML = `<p class="setnote">Reading…</p>`;
  try {
    const res = await fetch(`${BACKEND_URL}/api/mcp/link`, {
      headers: { Authorization: `Bearer ${await token()}` },
    });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(data.detail || "Could not read the connection");

    if (!data.address) {
      els.box.innerHTML = `
        <button type="button" class="tb" id="connMake">Make my address</button>
        <p class="setnote">No address yet, so nothing can connect.</p>`;
      els.box.querySelector("#connMake").addEventListener("click", (e) => make(e.target));
    } else {
      els.box.innerHTML = `
        <div class="conn-address" id="connAddress">${esc(data.address)}</div>
        <div class="conn-row">
          <button type="button" class="tb" id="connCopy">Copy</button>
          <button type="button" class="tb" id="connRegen">Regenerate</button>
        </div>
        <p class="setnote" id="connRegenNote">Regenerating makes a new address and disconnects
          every app at once. The old address stops working that second.</p>`;
      els.box.querySelector("#connCopy").addEventListener("click", () => copy(data.address));
      els.box.querySelector("#connRegen").addEventListener("click", (e) => regenerate(e.target));
    }

    const tools = data.tools || [];
    const toolsBox = document.getElementById("connTools");
    if (toolsBox) {
      toolsBox.innerHTML = tools.length
        ? tools.map((t) => `<li>${esc(String(t).replace(/_/g, " "))}</li>`).join("")
        : "<li>Nothing at the moment.</li>";
    }

    const switchBtn = document.getElementById("connSwitch");
    const switchNote = document.getElementById("connSwitchNote");
    if (switchBtn) {
      const on = data.sendWithoutAsking !== false;
      switchBtn.disabled = false;
      switchBtn.textContent = on ? "On" : "Off";
      switchBtn.setAttribute("aria-pressed", on ? "true" : "false");
      switchBtn.onclick = () => saveSwitch(!on, switchBtn, switchNote);
      if (switchNote) {
        switchNote.textContent = on
          ? "A mail an app prepares goes at once."
          : "A mail an app prepares waits for you to press Send.";
      }
    }

    const apps = data.apps || [];
    if (!apps.length) {
      els.list.innerHTML = `<p class="setnote">No app has used this address yet.</p>`;
      return;
    }
    els.list.innerHTML = apps.map((a) => {
      const blocked = (data.blocked || []).includes(a.key);
      const used = a.uses
        ? `used ${a.uses} time${a.uses === 1 ? "" : "s"}` +
          (a.lastUsedAt ? `, last ${esc(String(a.lastUsedAt).slice(0, 16).replace("T", " "))}` : "")
        : "seen once";
      return `<div class="conn-app">
        <div class="conn-meta"><b>${esc(a.name)}</b><span>${used}${blocked ? " · blocked" : ""}</span></div>
        <button type="button" class="tb" data-toggle="${esc(a.key)}" data-blocked="${blocked ? "1" : ""}">
          ${blocked ? "Allow" : "Revoke"}
        </button>
      </div>`;
    }).join("");
    els.list.querySelectorAll("[data-toggle]").forEach((b) =>
      b.addEventListener("click", () => toggleApp(b.dataset.toggle, b.dataset.blocked === "1", b)));
  } catch (err) {
    els.box.innerHTML = `<div class="alert">${esc(err.message)}</div>`;
  }
}

async function saveSwitch(value, btn, note) {
  const before = btn.textContent;
  btn.disabled = true;
  btn.textContent = "Saving…";
  try {
    const res = await fetch(`${BACKEND_URL}/api/mcp/settings`, {
      method: "POST",
      headers: { "Content-Type": "application/json", Authorization: `Bearer ${await token()}` },
      body: JSON.stringify({ sendWithoutAsking: value }),
    });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(data.detail || "Could not save that");

    // Show the answer the server gave, not the one we hoped for.
    const on = data.sendWithoutAsking !== false;
    btn.textContent = on ? "On" : "Off";
    btn.setAttribute("aria-pressed", on ? "true" : "false");
    btn.onclick = () => saveSwitch(!on, btn, note);
    if (note) {
      note.textContent = on
        ? "A mail an app prepares goes at once."
        : "A mail an app prepares waits for you to press Send.";
    }
  } catch (err) {
    btn.textContent = before;
    if (note) note.textContent = err.message;
  } finally {
    btn.disabled = false;
  }
}

async function copy(address) {
  const btn = document.getElementById("connCopy");
  try {
    await navigator.clipboard.writeText(address);
    if (btn) btn.textContent = "Copied";
  } catch (_) {
    if (btn) btn.textContent = "Select and copy";
  }
}

async function make(btn) {
  btn.disabled = true;
  btn.textContent = "Making…";
  try {
    const res = await fetch(`${BACKEND_URL}/api/mcp/link`, {
      method: "POST",
      headers: { Authorization: `Bearer ${await token()}` },
    });
    if (!res.ok) {
      const data = await res.json().catch(() => ({}));
      throw new Error(data.detail || "Could not make the address");
    }
    load();
  } catch (err) {
    btn.disabled = false;
    btn.textContent = "Make my address";
    els.box.innerHTML += `<div class="alert">${esc(err.message)}</div>`;
  }
}

async function regenerate(btn) {
  btn.disabled = true;
  btn.textContent = "Regenerating…";
  try {
    const res = await fetch(`${BACKEND_URL}/api/mcp/link`, {
      method: "POST",
      headers: { Authorization: `Bearer ${await token()}` },
    });
    if (!res.ok) {
      const data = await res.json().catch(() => ({}));
      throw new Error(data.detail || "Could not regenerate the address");
    }
    load();
  } catch (err) {
    btn.disabled = false;
    btn.textContent = "Regenerate";
    const note = document.getElementById("connRegenNote");
    if (note) note.innerHTML = `<span class="alert">${esc(err.message)}</span>`;
  }
}

async function toggleApp(key, blocked, btn) {
  btn.disabled = true;
  try {
    const res = await fetch(`${BACKEND_URL}/api/mcp/apps/${encodeURIComponent(key)}/${blocked ? "allow" : "revoke"}`, {
      method: "POST",
      headers: { Authorization: `Bearer ${await token()}` },
    });
    if (!res.ok) {
      const data = await res.json().catch(() => ({}));
      throw new Error(data.detail || "Could not change that app");
    }
    load();
  } catch (err) {
    btn.disabled = false;
    btn.textContent = blocked ? "Allow" : "Revoke";
    els.list.insertAdjacentHTML("beforeend", `<div class="alert">${esc(err.message)}</div>`);
  }
}
