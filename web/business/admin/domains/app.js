import { start, token, esc, BACKEND } from "../admin.js?v20261220j";
start("../");

  // The page must wait for the first answer from Firebase before it asks the server
  // anything, or it arrives with no token and the server says to sign in.
  const body = document.getElementById("body");
  const claimMsg = document.getElementById("claimMsg");
  const claimBtn = document.getElementById("claimBtn");
  const domainInput = document.getElementById("domainInput");

  function recordRow(r) {
    const extra = r.priority ? ` <span class="muted">priority ${esc(r.priority)}</span>` : "";
    return `<tr><td><b>${esc(r.type)}</b></td><td><code>${esc(r.host || "@")}</code></td>
      <td><code>${esc(r.value)}</code>${extra}</td><td>${esc(r.status || "pending")}</td></tr>`;
  }

  function domainCard(d) {
    const state = d.verified ? "verified" : "waiting";
    const rows = (d.dnsRecords || []).map(recordRow).join("");
    return `<div class="card">
      <div class="head"><div>
        <h2 style="margin:0;font-size:19px">${esc(d.domain)}</h2>
        <p class="sub" style="margin:2px 0 0">${state}${d.checkedAt ? " · checked " + esc(d.checkedAt) : ""}</p>
      </div>
      <button class="btn" type="button" data-check="${esc(d.domain)}">Check now</button>
      <button class="plain" type="button" data-remove="${esc(d.domain)}">Remove</button></div>
      ${rows ? `<table style="margin-top:12px"><tr><th>Type</th><th>Host</th><th>Value</th><th>State</th></tr>${rows}</table>` : '<p class="muted">No records yet.</p>'}
      <p class="muted" id="msg-${esc(d.domain)}"></p>
    </div>`;
  }

  // The catch-all: one mailbox takes what a typo would otherwise lose.
  const catchNote = document.getElementById("catchNote");
  async function loadCatchAll() {
    try {
      const res = await fetch(`${BACKEND}/api/orgs/catchall`, { headers: { Authorization: `Bearer ${await token()}` } });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) return;
      const box = document.getElementById("catchAll");
      if (box) box.value = data.address ? data.address.split("@")[0] : "";
      catchNote.textContent = data.address
        ? `On. Everything sent to a name that does not exist goes to ${data.address}.`
        : "Off. Mail to a name that does not exist is refused.";
    } catch (_) {}
  }
  async function saveCatchAll(value) {
    catchNote.className = "muted";
    catchNote.textContent = "Saving…";
    try {
      const res = await fetch(`${BACKEND}/api/orgs/catchall`, {
        method: "POST",
        headers: { "Content-Type": "application/json", Authorization: `Bearer ${await token()}` },
        body: JSON.stringify({ address: value }),
      });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(data.detail || "Could not save that.");
      await loadCatchAll();
    } catch (err) {
      catchNote.className = "err";
      catchNote.textContent = err.message || "Could not save that.";
    }
  }
  document.getElementById("catchSave")?.addEventListener("click", () => {
    saveCatchAll((document.getElementById("catchAll") || {}).value || "");
  });
  document.getElementById("catchClear")?.addEventListener("click", () => saveCatchAll(""));
  loadCatchAll();

  async function load() {
    try {
      const res = await fetch(`${BACKEND}/api/domains`, { headers: { Authorization: `Bearer ${await token()}` } });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(data.detail || "This account may not see domains.");
      const list = data.domains || [];
      const n = document.getElementById("n");
      if (n) n.textContent = list.length;
      const tile = (i, v) => { const el = document.querySelectorAll(".tile b")[i]; if (el) el.textContent = v; };
      tile(1, list.filter(d => d.verified).length);
      tile(2, list.filter(d => !d.verified).length);
      body.innerHTML = list.length
        ? list.map(domainCard).join("")
        : '<div class="card"><p class="muted">No domain yet. Add the one you own above.</p></div>';
    } catch (e) {
      body.innerHTML = `<div class="card"><p class="err">${esc(e.message || "Could not read the domains.")}</p></div>`;
    }
  }

  body.addEventListener("click", async (e) => {
    const drop = e.target.closest("[data-remove]");
    if (drop) {
      const domain = drop.getAttribute("data-remove");
      if (!confirm(`Remove ${domain}? Mail to it stops arriving.`)) return;
      drop.disabled = true;
      try {
        const res = await fetch(`${BACKEND}/api/domains/remove`, {
          method: "POST",
          headers: { "Content-Type": "application/json", Authorization: `Bearer ${await token()}` },
          body: JSON.stringify({ domain }),
        });
        const data = await res.json().catch(() => ({}));
        if (!res.ok) throw new Error(data.detail || "Could not remove that domain.");
        await load();
      } catch (err) {
        const note = document.getElementById(`msg-${domain}`);
        if (note) { note.className = "err"; note.textContent = err.message || "Could not remove that domain."; }
        drop.disabled = false;
      }
      return;
    }
    const btn = e.target.closest("[data-check]");
    if (!btn) return;
    const domain = btn.getAttribute("data-check");
    const msg = document.getElementById(`msg-${domain}`);
    btn.disabled = true;
    if (msg) { msg.className = "muted"; msg.textContent = "Looking up the records…"; }
    try {
      const res = await fetch(`${BACKEND}/api/domains/check`, {
        method: "POST",
        headers: { "Content-Type": "application/json", Authorization: `Bearer ${await token()}` },
        body: JSON.stringify({ domain }),
      });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(data.detail || "Could not check that domain.");
      await load();
      const again = document.getElementById(`msg-${domain}`);
      if (again) {
        again.className = data.verified ? "muted" : "err";
        again.textContent = data.verified
          ? "Verified. Mail can now use this domain."
          : (data.detail || data.reason || "Not verified yet. Add the records marked pending, then check again.");
      }
    } catch (err) {
      if (msg) { msg.className = "err"; msg.textContent = err.message || "Could not check that domain."; }
      btn.disabled = false;
    }
  });

  claimBtn.addEventListener("click", async () => {
    const domain = domainInput.value.trim().toLowerCase().replace(/^https?:\/\//, "").replace(/\/$/, "");
    if (!domain) { claimMsg.className = "err"; claimMsg.textContent = "Type the domain first."; return; }
    claimBtn.disabled = true;
    claimMsg.className = "muted";
    claimMsg.textContent = "Adding…";
    try {
      const res = await fetch(`${BACKEND}/api/domains/add`, {
        method: "POST",
        headers: { "Content-Type": "application/json", Authorization: `Bearer ${await token()}` },
        body: JSON.stringify({ domain }),
      });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(data.detail || "Could not add that domain.");
      claimMsg.className = "muted";
      claimMsg.textContent = "Added. Paste these records at your DNS provider, then press Check now.";
      domainInput.value = "";
      await load();
      // If the list did not come back with it (a slow read, a refused list), the answer to
      // the add already holds the records, so they are drawn from that instead of nothing.
      const info = data.domainInfo || {};
      if (info.domain && !body.textContent.includes(info.domain)) {
        body.insertAdjacentHTML("afterbegin", domainCard({
          domain: info.domain,
          verified: !!info.verified,
          dnsRecords: info.dnsRecords || [],
          checkedAt: info.checkedAt || "",
        }));
      }
    } catch (e) {
      claimMsg.className = "err";
      claimMsg.textContent = e.message || "Could not add that domain.";
    } finally {
      claimBtn.disabled = false;
    }
  });

  load();
