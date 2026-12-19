import { start, token, esc, BACKEND } from "../admin.js?v20261220j";
start("../");

  function size(n) {
    const v = Number(n || 0);
    if (v >= 1073741824) return (v / 1073741824).toFixed(2) + " GB";
    if (v >= 1048576) return (v / 1048576).toFixed(1) + " MB";
    if (v >= 1024) return (v / 1024).toFixed(1) + " KB";
    return v + " B";
  }

  async function load() {
    const list = document.getElementById("body");
    try {
      const res = await fetch(`${BACKEND}/api/orgs/storage`, { headers: { Authorization: `Bearer ${await token()}` } });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(data.detail || "This account may not see the space.");

      if (!data.isOwner) {
        document.getElementById("poolCard").hidden = true;
        document.querySelector(".tiles").hidden = true;
        list.innerHTML = `<div class="card"><p class="muted">Your own space: <b>${size(data.usedBytes)}</b> used.
          The company total is the owner's to see.</p></div>`;
        return;
      }

      document.getElementById("poolDomain").textContent = data.domain || "No domain yet";
      // The plan pays for the pool, so name it, and say when it runs out.
      const plan = String(data.plan || "pending").toLowerCase();
      const planWord = plan === "pending" ? "plan not paid yet"
        : plan === "basic" ? "Basic plan · ₹49"
        : plan === "business" ? "Business plan · ₹99"
        : plan === "free" ? "Free plan" : plan;
      const ends = data.planEndsAt ? " · ends " + String(data.planEndsAt).slice(0, 10) : "";
      document.getElementById("poolPlan").textContent = planWord + ends;
      document.getElementById("poolUsed").textContent = size(data.usedBytes);
      document.getElementById("poolLimit").textContent = size(data.limitBytes);
      const pct = data.limitBytes ? Math.min(100, Math.round((data.usedBytes / data.limitBytes) * 100)) : 0;
      document.getElementById("meterFill").style.width = pct + "%";
      document.getElementById("meterFill").className = pct >= 90 ? "full" : "";
      document.getElementById("poolNote").textContent = data.limitBytes
        ? pct + "% of the company pool is used."
        : "No pool size yet. It comes with the plan.";

      const rows = data.members || [];
      document.getElementById("n").textContent = rows.length;
      document.getElementById("tUsed").textContent = size(data.usedBytes);
      document.getElementById("tLeft").textContent = size(Math.max(0, data.limitBytes - data.usedBytes));

      list.innerHTML = rows.length
        ? `<div class="card"><table><tr><th>Address</th><th>Role</th><th>Used</th></tr>${rows
            .sort((a, b) => b.usedBytes - a.usedBytes)
            .map(r => `<tr><td><code>${esc(r.address)}</code></td><td>${esc(r.role)}</td><td>${size(r.usedBytes)}</td></tr>`)
            .join("")}</table></div>`
        : '<div class="card"><p class="muted">Nobody else yet. Add people on the People screen.</p></div>';
    } catch (e) {
      const msg = String(e.message || "Could not read the space.");
      list.innerHTML = /business account/i.test(msg)
        ? `<div class="card"><p class="muted">A domain comes first. Add the one you own on the
             <a href="../domains/">Domains</a> screen.</p></div>`
        : `<div class="card"><p class="err">${esc(msg)}</p></div>`;
    }
  }
  load();
