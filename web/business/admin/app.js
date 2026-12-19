import { start, token, esc, BACKEND } from "./admin.js?v20261220j";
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
  const size = (n) => {
    const v = Number(n || 0);
    if (v >= 1024 ** 3) return (v / 1024 ** 3).toFixed(2) + " GB";
    if (v >= 1024 ** 2) return (v / 1024 ** 2).toFixed(1) + " MB";
    if (v >= 1024) return (v / 1024).toFixed(1) + " KB";
    return v + " B";
  };

  try {
    const o = await get("/api/orgs/overview");
    document.getElementById("tPeople").textContent = o.people;
    document.getElementById("tActive").textContent = o.active;
    document.getElementById("tSpace").textContent = size(o.usedBytes);
    document.getElementById("tWeek").textContent = o.weekReceived + o.weekSent;
    document.getElementById("weekNote").textContent =
      `${o.weekReceived} in, ${o.weekSent} out` + (o.plan ? ` · ${o.plan} plan` : "");

    // Seven bars, each a day. The taller of the two bars in a day is the one that decides
    // the height, so the picture never runs off the card.
    const top = Math.max(1, ...o.days.map(d => Math.max(d.received, d.sent)));
    document.getElementById("chart").innerHTML = o.days.map(d => {
      const inH = Math.round((d.received / top) * 130);
      const outH = Math.round((d.sent / top) * 130);
      return `<div style="flex:1;display:flex;gap:4px;align-items:flex-end;height:140px">
        <div title="${d.received} in" style="flex:1;height:${Math.max(2, inH)}px;border-radius:6px 6px 0 0;
          background:linear-gradient(180deg,#2f7bf0,#1a5fcc)"></div>
        <div title="${d.sent} out" style="flex:1;height:${Math.max(2, outH)}px;border-radius:6px 6px 0 0;
          background:linear-gradient(180deg,#9fc3f7,#7aa9ee)"></div>
      </div>`;
    }).join("");
    document.getElementById("chartLabels").innerHTML = o.days.map(d => {
      const day = new Date(d.day + "T00:00:00Z");
      const label = day.toLocaleDateString("en-IN", { weekday: "short", timeZone: "UTC" });
      return `<div style="flex:1;text-align:center;font-size:11.5px;color:var(--muted)">${label}</div>`;
    }).join("");

    document.getElementById("busiest").innerHTML = (o.busiest || []).length
      ? (o.busiest || []).map(b => `<div style="display:flex;justify-content:space-between;gap:12px;padding:7px 0;border-bottom:1px solid var(--border)">
          <code>${esc(b.address)}</code><b>${size(b.usedBytes)}</b></div>`).join("")
      : "Nobody yet.";

    const body = document.getElementById("body");
    body.className = "";
    body.innerHTML = `<b>Everyone</b>
      <div class="muted" style="margin-top:8px">${o.people} people · ${o.active} active · ${o.invited} invited · ${o.suspended} suspended · ${size(o.usedBytes)} of ${size(o.limitBytes)} used</div>
      <p class="muted" style="margin-top:10px">Counts and days only. No subject and no body is ever read here.</p>`;
  } catch (e) {
    document.getElementById("notPanel").hidden = false;
    body.className = "err";
    body.textContent = e.message || "Could not read the panel.";
  }
