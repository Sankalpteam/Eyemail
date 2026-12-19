import { start, token, esc, BACKEND } from "../admin.js?v20261220j";
start("../");

  const msg = document.getElementById("msg");
  const list = document.getElementById("list");

  async function load() {
    try {
      const res = await fetch(`${BACKEND}/api/mcp/link`, { headers: { Authorization: `Bearer ${await token()}` } });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(data.detail || "This account may not see the connector.");
      const has = !!data.address;
      document.getElementById("linkState").textContent = has ? "Your link is ready" : "No link yet";
      document.getElementById("linkWhen").textContent = data.createdAt ? "made " + String(data.createdAt).slice(0, 10) : "";
      document.getElementById("linkBox").hidden = !has;
      document.getElementById("makeBtn").hidden = has;
      if (has) document.getElementById("linkValue").value = data.address;
      document.getElementById("n").textContent = (data.apps || []).length;
      document.getElementById("blockedN").textContent = (data.blocked || []).length;
      document.getElementById("toolsN").textContent = (data.tools || []).length;

      const rows = (data.apps || []).map(a => `<tr><td><b>${esc(a.name)}</b></td><td>${esc(a.lastUsedAt).slice(0, 16)}</td><td>${esc(a.uses)}</td>
        <td><button class="plain" type="button" data-revoke="${esc(a.key)}">Revoke</button></td></tr>`).join("");
      list.innerHTML = `<div class="card">${rows
        ? `<table><tr><th>App</th><th>Last used</th><th>Calls</th><th></th></tr>${rows}</table>`
        : '<p class="muted">No app has connected yet. Give the link to one, and it appears here by itself.</p>'}</div>`;
    } catch (e) {
      list.innerHTML = `<div class="card"><p class="err">${esc(e.message || "Could not read the connector.")}</p></div>`;
    }
  }

  document.getElementById("makeBtn").addEventListener("click", async () => {
    msg.className = "muted"; msg.textContent = "Making…";
    try {
      const res = await fetch(`${BACKEND}/api/mcp/link`, { method: "POST", headers: { Authorization: `Bearer ${await token()}` } });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(data.detail || "Could not make the link.");
      msg.textContent = "Made. Copy it into the assistant you want to connect.";
      await load();
    } catch (e) { msg.className = "err"; msg.textContent = e.message || "Could not make the link."; }
  });

  document.getElementById("regenBtn").addEventListener("click", async () => {
    if (!confirm("Regenerate? Every app connected now is stopped, and must be connected again.")) return;
    msg.className = "muted"; msg.textContent = "Regenerating…";
    try {
      const res = await fetch(`${BACKEND}/api/mcp/link`, { method: "POST", headers: { Authorization: `Bearer ${await token()}` } });
      if (!res.ok) throw new Error("Could not regenerate the link.");
      msg.textContent = "A new link is in place, and the old one is dead.";
      await load();
    } catch (e) { msg.className = "err"; msg.textContent = e.message || "Could not regenerate."; }
  });

  document.getElementById("copyBtn").addEventListener("click", async () => {
    const box = document.getElementById("linkValue");
    box.select();
    try { await navigator.clipboard.writeText(box.value); msg.textContent = "Copied."; }
    catch (_) { msg.textContent = "Select it and copy by hand."; }
  });

  list.addEventListener("click", async (e) => {
    const btn = e.target.closest("[data-revoke]");
    if (!btn) return;
    btn.disabled = true;
    try {
      const key = btn.getAttribute("data-revoke");
      const res = await fetch(`${BACKEND}/api/mcp/apps/${encodeURIComponent(key)}/revoke`, { method: "POST", headers: { Authorization: `Bearer ${await token()}` } });
      if (!res.ok) throw new Error("Could not revoke that app.");
      await load();
    } catch (err) { msg.className = "err"; msg.textContent = err.message || "Could not revoke that app."; btn.disabled = false; }
  });

  load();
