import { start, token, esc, BACKEND } from "../admin.js?v20261220i";
start("../");

  const msg = document.getElementById("msg");

  async function load() {
    try {
      const res = await fetch(`${BACKEND}/api/orgs/security`, { headers: { Authorization: `Bearer ${await token()}` } });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(data.detail || "Could not read the rules.");
      document.getElementById("minLength").value = data.minLength || 8;
      document.getElementById("needNumber").checked = !!data.needNumber;
      document.getElementById("needSymbol").checked = !!data.needSymbol;
      document.getElementById("requireCode").checked = !!data.requireCode;
    } catch (e) { msg.className = "err"; msg.textContent = e.message || "Could not read the rules."; }
  }

  document.getElementById("saveBtn").addEventListener("click", async () => {
    msg.className = "muted"; msg.textContent = "Saving…";
    try {
      const res = await fetch(`${BACKEND}/api/orgs/security`, {
        method: "POST",
        headers: { "Content-Type": "application/json", Authorization: `Bearer ${await token()}` },
        body: JSON.stringify({
          minLength: Number(document.getElementById("minLength").value || 8),
          needNumber: document.getElementById("needNumber").checked,
          needSymbol: document.getElementById("needSymbol").checked,
          requireCode: document.getElementById("requireCode").checked,
        }),
      });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(data.detail || "Could not save the rules.");
      msg.textContent = "Saved. New passwords must follow them, and a code is asked for at sign in when it is on.";
    } catch (e) { msg.className = "err"; msg.textContent = e.message || "Could not save the rules."; }
  });

  load();
