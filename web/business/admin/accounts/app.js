import { start, token, esc, BACKEND } from "../admin.js?v20261220j";
start("../");

  // The page must wait for the first answer from Firebase before it asks the server
  // anything, or it arrives with no token and the server says to sign in.
  const body = document.getElementById("body");
  try {
    const res = await fetch(`${BACKEND}/api/admin/accounts`, { headers: { Authorization: `Bearer ${await token()}` } });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(data.detail || "This account may not see accounts.");
    const rows = (data.accounts || []).map(r => `<tr><td><code>${r.address}</code></td><td>${r.kind}</td><td>${r.status}</td><td>${r.createdAt}</td></tr>`).join("");
    const n = document.getElementById("n");
    if (n) n.textContent = (data.accounts || []).length;
    const owners = (data.accounts || []).filter(r => r.kind === "business").length;
    const staff = (data.accounts || []).filter(r => r.kind === "personal").length;
    const tile = (i, v) => { const el = document.querySelectorAll(".tile b")[i]; if (el) el.textContent = v; };
    tile(1, owners); tile(2, staff);
    body.className = "";
    body.innerHTML = rows
      ? `<table><tr><th>Address</th><th>Kind</th><th>Status</th><th>Made</th></tr>${rows}</table>`
      : '<p class="muted">No mailbox yet.</p>';
  } catch (e) {
    body.className = "err";
    body.textContent = e.message || "This account may not see accounts.";
  }
