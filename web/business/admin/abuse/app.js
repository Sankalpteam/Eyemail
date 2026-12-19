import { start, token, esc, BACKEND } from "../admin.js?v20261220i";
start("../");

  // The page must wait for the first answer from Firebase before it asks the server
  // anything, or it arrives with no token and the server says to sign in.
  const body = document.getElementById("body");
  try {
    const res = await fetch(`${BACKEND}/api/admin/abuse`, { headers: { Authorization: `Bearer ${await token()}` } });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(data.detail || "This account may not see limits.");
    const rows = (data.accounts || []).map(r => `<tr><td><code>${r.address}</code></td><td>${r.sentToday}</td><td>${r.limit}</td></tr>`).join("");
    const n = document.getElementById("n");
    if (n) n.textContent = (data.accounts || []).length;
    const rowsAll = data.accounts || [];
    const near = rowsAll.filter(r => Number(r.limit) > 0 && Number(r.sentToday) / Number(r.limit) >= 0.8).length;
    const blocked = rowsAll.filter(r => Number(r.limit) > 0 && Number(r.sentToday) >= Number(r.limit)).length;
    const tile = (i, v) => { const el = document.querySelectorAll(".tile b")[i]; if (el) el.textContent = v; };
    tile(1, near); tile(2, blocked);
    body.className = "";
    body.innerHTML = rows
      ? `<table><tr><th>Address</th><th>Sent today</th><th>Limit</th></tr>${rows}</table>`
      : '<p class="muted">Nothing to show yet.</p>';
  } catch (e) {
    body.className = "err";
    body.textContent = e.message || "This account may not see limits.";
  }
