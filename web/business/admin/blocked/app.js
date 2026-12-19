import { start, token, esc, BACKEND } from "../admin.js?v20261220i";
start("../");

  const msg = document.getElementById("msg");
  const list = document.getElementById("list");

  async function load() {
    try {
      const res = await fetch(`${BACKEND}/api/orgs/blocklist`, { headers: { Authorization: `Bearer ${await token()}` } });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(data.detail || "Could not read the list.");
      const rows = (data.blocked || []).map(b => `<tr><td><code>${esc(b.value)}</code></td><td>${esc(b.kind)}</td>
        <td>${esc(String(b.createdAt).slice(0, 10))}</td>
        <td><button class="plain" type="button" data-allow="${esc(b.value)}">Allow again</button></td></tr>`).join("");
      list.innerHTML = `<div class="card">${rows
        ? `<table><tr><th>Sender</th><th>Kind</th><th>Since</th><th></th></tr>${rows}</table>`
        : '<p class="muted">Nobody is blocked. Mail from every sender is being accepted.</p>'}</div>`;
    } catch (e) {
      list.innerHTML = `<div class="card"><p class="err">${esc(e.message || "Could not read the list.")}</p></div>`;
    }
  }

  document.getElementById("addBtn").addEventListener("click", async () => {
    const value = document.getElementById("blockValue").value.trim();
    msg.className = "muted"; msg.textContent = "Blocking…";
    try {
      const res = await fetch(`${BACKEND}/api/orgs/blocklist`, {
        method: "POST",
        headers: { "Content-Type": "application/json", Authorization: `Bearer ${await token()}` },
        body: JSON.stringify({ value }),
      });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(data.detail || "Could not block that.");
      msg.textContent = `${data.value} is blocked.`;
      document.getElementById("blockValue").value = "";
      await load();
    } catch (e) { msg.className = "err"; msg.textContent = e.message || "Could not block that."; }
  });

  list.addEventListener("click", async (e) => {
    const btn = e.target.closest("[data-allow]");
    if (!btn) return;
    btn.disabled = true;
    try {
      const res = await fetch(`${BACKEND}/api/orgs/blocklist/${encodeURIComponent(btn.getAttribute("data-allow"))}`, {
        method: "DELETE", headers: { Authorization: `Bearer ${await token()}` },
      });
      if (!res.ok) throw new Error("Could not allow that sender again.");
      await load();
    } catch (err) { msg.className = "err"; msg.textContent = err.message; btn.disabled = false; }
  });

  load();
