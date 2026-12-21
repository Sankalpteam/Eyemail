import { start, token, esc, BACKEND } from "../admin.js?v20261220j";
start("../");


  const list = document.getElementById("list");
  const msg = document.getElementById("msg");
  const addBtn = document.getElementById("addBtn");
  const addressInput = document.getElementById("addressInput");

  function size(n) {
    const v = Number(n || 0);
    if (v >= 1073741824) return (v / 1073741824).toFixed(2) + " GB";
    if (v >= 1048576) return (v / 1048576).toFixed(1) + " MB";
    if (v >= 1024) return (v / 1024).toFixed(1) + " KB";
    return v + " B";
  }

  let people = [];
  let openAddress = "";

  async function showDetail(address) {
    openAddress = address;
    const person = people.find(r => r.address === address);
    const box = document.getElementById("detail");
    if (!person) { box.innerHTML = ""; return; }
    const { personCard } = await import("./person.js");
    personCard(box, person, { backend: BACKEND, token, reload: load });
    renderList();
  }





  function renderList() {
    const shown = people.filter(r => r.address !== openAddress);
    const list = document.getElementById("list");
    if (!people.length) {
      list.innerHTML = '<div class="card"><p class="muted">Nobody yet. Add the first person above.</p></div>';
      return;
    }
    if (!shown.length) {
      list.innerHTML = '<div class="card"><p class="muted">The person above is open. Close them to see the rest again.</p></div>';
      return;
    }
    list.innerHTML = `<div class="card"><table><tr><th>Address</th><th>Role</th><th>State</th><th>Added</th><th></th></tr>${shown.map(r => `<tr data-open="${esc(r.address)}" style="cursor:pointer"><td><code>${esc(r.address)}</code></td><td>${esc(r.role)}</td><td>${esc(r.status)}</td><td>${esc(r.addedAt)}</td>
      <td><button class="plain" type="button" data-state="${esc(r.address)}" data-to="${r.status === "suspended" ? "active" : "suspended"}">${r.status === "suspended" ? "Switch on" : "Suspend"}</button>
      <button class="plain" type="button" data-remove="${esc(r.address)}">Remove</button></td></tr>`).join("")}</table></div>`;
  }

  // A list of names becomes a list of mailboxes, and the answer says what could not be made.
  const importFile = document.getElementById("importFile");
  if (importFile) {
    importFile.addEventListener("change", async () => {
      const file = importFile.files && importFile.files[0];
      if (!file) return;
      const note = document.getElementById("importNote");
      note.className = "muted";
      note.textContent = "Reading the file…";
      try {
        const text = await file.text();
        const names = text.split(/[\n,;]+/)
          .map((x) => x.trim().replace(/^["']|["']$/g, ""))
          .filter((x) => x && !/^(name|email|address)$/i.test(x));
        if (!names.length) throw new Error("That file had no names in it.");
        note.textContent = `Making ${names.length} mailbox${names.length > 1 ? "es" : ""}…`;
        const res = await fetch(`${BACKEND}/api/orgs/members/import`, {
          method: "POST",
          headers: { "Content-Type": "application/json", Authorization: `Bearer ${await token()}` },
          body: JSON.stringify({ addresses: names }),
        });
        const data = await res.json().catch(() => ({}));
        if (!res.ok) throw new Error(data.detail || "The import could not be done.");
        const made = (data.made || []).length;
        const skipped = (data.skipped || []);
        note.textContent = made
          ? `${made} made.` + (skipped.length ? ` ${skipped.length} left out: ` + skipped.slice(0, 4).map(s => `${s.address} (${s.why})`).join(", ") : "")
          : `Nothing was made. ` + skipped.slice(0, 4).map(s => `${s.address} (${s.why})`).join(", ");
        importFile.value = "";
        await load();
      } catch (err) {
        note.className = "err";
        note.textContent = err.message || "The import could not be done.";
      }
    });
  }

  async function load() {
    try {
      const res = await fetch(`${BACKEND}/api/orgs/members`, { headers: { Authorization: `Bearer ${await token()}` } });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(data.detail || "This account may not see the people.");
      const rows = data.members || [];
      people = rows;
      document.getElementById("n").textContent = rows.length;
      document.getElementById("active").textContent = rows.filter(r => r.status === "active").length;
      document.getElementById("invited").textContent = rows.filter(r => r.status !== "active").length;
      renderList();
    } catch (e) {
      const msg = String(e.message || "Could not read the people.");
      list.innerHTML = /business account/i.test(msg)
        ? `<div class="card"><p class="muted">A domain comes first. Add the one you own on the
             <a href="../domains/">Domains</a> screen, then come back and add people.</p></div>`
        : `<div class="card"><p class="err">${esc(msg)}</p></div>`;
    }
  }

  // The list handles its own rows. Everything inside the card is handled by person.js,
  // so one click can never be picked up by two places.
  list.addEventListener("click", async (e) => {
    const row = e.target.closest("[data-open]");
    if (row) { showDetail(row.getAttribute("data-open")); return; }
    const btn = e.target.closest("[data-remove]");
    if (!btn) return;
    const address = btn.getAttribute("data-remove");
    if (!confirm(`Remove ${address}? Their mail is deleted with them.`)) return;
    btn.disabled = true;
    try {
      const res = await fetch(`${BACKEND}/api/orgs/members/${encodeURIComponent(address)}`, {
        method: "DELETE",
        headers: { Authorization: `Bearer ${await token()}` },
      });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(data.detail || "Could not remove that person.");
      await load();
    } catch (err) {
      msg.className = "err";
      msg.textContent = err.message || "Could not remove that person.";
      btn.disabled = false;
    }
  });

  // A close, or any action inside the card, is answered by the card itself.
  document.getElementById("detail").addEventListener("click", async (e) => {
    const target = e.target;
    if (target.closest("[data-close]")) {
      document.getElementById("detail").innerHTML = "";
      openAddress = "";
      load();
      return;
    }
    const api = { backend: BACKEND, token };
    const addressOf = (el) => el.getAttribute("data-address") || el.getAttribute("data-state") ||
      el.getAttribute("data-alias") || el.getAttribute("data-vacation") || el.getAttribute("data-vacation-off") ||
      el.getAttribute("data-policy") || el.getAttribute("data-signature") || el.getAttribute("data-reset") || el.getAttribute("data-remove") ||
      el.getAttribute("data-of");
    const el = target.closest("[data-state],[data-dir],[data-alias],[data-drop-alias],[data-vacation],[data-vacation-off],[data-policy],[data-signature],[data-reset],[data-remove]");
    if (!el) return;
    e.stopPropagation();
    el.disabled = true;
    try {
      const address = addressOf(el);
      let url = "", method = "POST", body = null;
      if (el.hasAttribute("data-state")) {
        url = `${BACKEND}/api/orgs/members/${encodeURIComponent(address)}/state`;
        body = { state: el.getAttribute("data-to") === "active" ? "active" : "suspended" };
      } else if (el.hasAttribute("data-dir")) {
        url = `${BACKEND}/api/orgs/members/${encodeURIComponent(address)}/state`;
        body = { [el.getAttribute("data-dir")]: el.getAttribute("data-to") === "true" };
      } else if (el.hasAttribute("data-policy")) {
        url = `${BACKEND}/api/orgs/members/${encodeURIComponent(address)}/policy`;
        body = {
          scope: (document.getElementById(`scope-${address}`) || {}).value || "anyone",
          outsideLimit: Number((document.getElementById(`outsideLimit-${address}`) || {}).value || 0),
        };
      } else if (el.hasAttribute("data-alias")) {
        url = `${BACKEND}/api/orgs/members/${encodeURIComponent(address)}/aliases`;
        body = { alias: (document.getElementById(`alias-${address}`) || {}).value || "" };
      } else if (el.hasAttribute("data-drop-alias")) {
        url = `${BACKEND}/api/orgs/members/${encodeURIComponent(address)}/aliases/${encodeURIComponent(el.getAttribute("data-drop-alias"))}`;
        method = "DELETE";
      } else if (el.hasAttribute("data-vacation")) {
        url = `${BACKEND}/api/orgs/members/${encodeURIComponent(address)}/vacation`;
        body = {
          on: true,
          message: (document.getElementById(`vacation-${address}`) || {}).value || "",
          until: (document.getElementById(`vacationUntil-${address}`) || {}).value || "",
        };
      } else if (el.hasAttribute("data-vacation-off")) {
        url = `${BACKEND}/api/orgs/members/${encodeURIComponent(address)}/vacation`;
        body = { on: false, message: "", until: "" };
      } else if (el.hasAttribute("data-signature")) {
        url = `${BACKEND}/api/orgs/members/${encodeURIComponent(address)}/signature`;
        body = { text: (document.getElementById(`sig-${address}`) || {}).value || "" };
      } else if (el.hasAttribute("data-reset")) {
        url = `${BACKEND}/api/orgs/members/${encodeURIComponent(address)}/reset`;
      } else if (el.hasAttribute("data-remove")) {
        if (!confirm(`Remove ${address}? Their mail is deleted with them.`)) { el.disabled = false; return; }
        url = `${BACKEND}/api/orgs/members/${encodeURIComponent(address)}`;
        method = "DELETE";
      }

      const res = await fetch(url, {
        method,
        headers: { "Content-Type": "application/json", Authorization: `Bearer ${await token()}` },
        body: body ? JSON.stringify(body) : undefined,
      });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(data.detail || "That could not be done.");
      if (el.hasAttribute("data-remove")) {
        document.getElementById("detail").innerHTML = "";
        await load();
        return;
      }
      await load();
      const fresh = people.find(r => r.address === address);
      if (fresh) showDetail(address);
    } catch (err) {
      msg.className = "err";
      msg.textContent = err.message || "That could not be done.";
    } finally {
      el.disabled = false;
    }
  });

  load();
