import { start, token, esc, BACKEND } from "./admin.js?v20261220i";
start("");
  // The page must wait for the first answer from Firebase before it asks the server
  // anything, or it arrives with no token and the server says to sign in.
  const body = document.getElementById("body");
  async function get(path) {
    const res = await fetch(`${BACKEND}${path}`, { headers: { Authorization: `Bearer ${await token()}` } });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(data.detail || "This account may not see the panel.");
    return data;
  }
  try {
    const [a, d, p] = await Promise.all([get("/api/admin/accounts"), get("/api/admin/domains"), get("/api/admin/payments")]);
    document.getElementById("tAccounts").textContent = (a.accounts || []).length;
    document.getElementById("tDomains").textContent = (d.domains || []).length;
    document.getElementById("tOrders").textContent = (p.orders || []).length;
    const rows = (a.accounts || []).slice(0, 6).map(r => `<tr><td><code>${r.address}</code></td><td>${r.kind}</td><td>${r.status}</td><td>${r.createdAt}</td></tr>`).join("");
    body.className = "";
    body.innerHTML = rows
      ? `<table><tr><th>Address</th><th>Kind</th><th>Status</th><th>Made</th></tr>${rows}</table>`
      : '<p class="muted">No mailbox yet.</p>';
  } catch (e) {
    document.getElementById("notPanel").hidden = false;
    body.className = "err";
    body.textContent = e.message || "Could not read the panel.";
  }
