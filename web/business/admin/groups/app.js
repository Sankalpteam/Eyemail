import { start, token, esc, BACKEND } from "../admin.js?v20261220i";
start("../");

  const msg = document.getElementById("msg");
  const list = document.getElementById("list");

  async function load() {
    try {
      const res = await fetch(`${BACKEND}/api/orgs/groups`, { headers: { Authorization: `Bearer ${await token()}` } });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(data.detail || "Could not read the groups.");
      const rows = (data.groups || []).map(g => `<tr><td><code>${esc(g.address)}</code></td>
        <td>${esc((g.members || []).join(", "))}</td><td>${(g.members || []).length}</td>
        <td><button class="plain" type="button" data-remove="${esc(g.address)}">Remove</button></td></tr>`).join("");
      list.innerHTML = `<div class="card">${rows
        ? `<table><tr><th>Address</th><th>People</th><th></th><th></th></tr>${rows}</table>`
        : '<p class="muted">No group yet. Make one, and mail to it reaches everyone in it.</p>'}</div>`;
    } catch (e) {
      list.innerHTML = `<div class="card"><p class="err">${esc(e.message || "Could not read the groups.")}</p></div>`;
    }
  }

  document.getElementById("addBtn").addEventListener("click", async () => {
    const name = document.getElementById("groupName").value.trim();
    const people = document.getElementById("groupMembers").value.split(",").map(s => s.trim()).filter(Boolean);
    msg.className = "muted"; msg.textContent = "Making…";
    try {
      const res = await fetch(`${BACKEND}/api/orgs/groups`, {
        method: "POST",
        headers: { "Content-Type": "application/json", Authorization: `Bearer ${await token()}` },
        body: JSON.stringify({ address: name, members: people }),
      });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(data.detail || "Could not make that group.");
      msg.textContent = `${data.address} is ready, and reaches ${data.members.length} people.`;
      document.getElementById("groupName").value = "";
      document.getElementById("groupMembers").value = "";
      await load();
    } catch (e) { msg.className = "err"; msg.textContent = e.message || "Could not make that group."; }
  });

  list.addEventListener("click", async (e) => {
    const btn = e.target.closest("[data-remove]");
    if (!btn) return;
    const address = btn.getAttribute("data-remove");
    if (!confirm(`Remove ${address}? Mail to it stops reaching the team.`)) return;
    btn.disabled = true;
    try {
      const res = await fetch(`${BACKEND}/api/orgs/groups/${encodeURIComponent(address)}`, {
        method: "DELETE", headers: { Authorization: `Bearer ${await token()}` },
      });
      if (!res.ok) throw new Error("Could not remove that group.");
      await load();
    } catch (err) { msg.className = "err"; msg.textContent = err.message; btn.disabled = false; }
  });

  load();
