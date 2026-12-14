// Approvals: a mail a connected app prepared, shown to the person before anything leaves.
//
// This is the only place a mail from an app can become a sent mail, and it happens only
// when the person presses Send here. Nothing in this file sends on its own.
import { BACKEND_URL } from "../firebase-config.js";

let currentUser = null;
let rootEl = null;

function esc(text) {
  return String(text == null ? "" : text)
    .replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;").replace(/'/g, "&#39;");
}

export function init(user, mountEl) {
  currentUser = user;
  rootEl = mountEl;
  refresh();
  // An app can prepare a mail at any time; look again now and then, and when the tab wakes.
  setInterval(refresh, 60000);
  document.addEventListener("visibilitychange", () => {
    if (document.visibilityState === "visible") refresh();
  });
}

async function token() {
  return currentUser.getIdToken();
}

export async function refresh() {
  if (!rootEl || !currentUser) return;
  try {
    const res = await fetch(`${BACKEND_URL}/api/mcp/approvals`, {
      headers: { Authorization: `Bearer ${await token()}` },
    });
    if (!res.ok) return;
    const data = await res.json().catch(() => ({}));
    const list = data.approvals || [];
    if (!list.length) {
      rootEl.innerHTML = "";
      rootEl.classList.add("hidden");
      return;
    }
    rootEl.classList.remove("hidden");
    rootEl.innerHTML = `<div class="approve-wrap">${list.map(card).join("")}</div>`;
    rootEl.querySelectorAll("[data-approve]").forEach((b) =>
      b.addEventListener("click", () => decide(b.dataset.approve, "approve", b)));
    rootEl.querySelectorAll("[data-reject]").forEach((b) =>
      b.addEventListener("click", () => decide(b.dataset.reject, "reject", b)));
  } catch (_) {
    // A mailbox that cannot read the queue must not show a broken bar.
  }
}

function card(item) {
  return `<div class="approve-card">
    <div class="approve-head">
      <b>${esc(item.subject || "(No Subject)")}</b>
      <span>to ${esc(item.to)} · prepared for you, not sent</span>
    </div>
    <div class="approve-body">${esc(item.body || "")}</div>
    <div class="approve-acts">
      <button type="button" class="tb send" data-approve="${esc(item.id)}">Send it</button>
      <button type="button" class="tb" data-reject="${esc(item.id)}">Throw away</button>
    </div>
  </div>`;
}

async function decide(id, action, btn) {
  const card = btn.closest(".approve-card");
  const buttons = card ? card.querySelectorAll("button") : [];
  buttons.forEach((b) => (b.disabled = true));
  btn.textContent = action === "approve" ? "Sending…" : "Discarding…";
  try {
    const res = await fetch(`${BACKEND_URL}/api/mcp/approvals/${encodeURIComponent(id)}/${action}`, {
      method: "POST",
      headers: { Authorization: `Bearer ${await token()}` },
    });
    if (!res.ok) {
      const data = await res.json().catch(() => ({}));
      throw new Error(data.detail || "That did not work");
    }
    if (card) card.remove();
    refresh();
  } catch (err) {
    buttons.forEach((b) => (b.disabled = false));
    btn.textContent = action === "approve" ? "Send it" : "Throw away";
    if (card) card.insertAdjacentHTML("beforeend", `<div class="alert">${esc(err.message)}</div>`);
  }
}
