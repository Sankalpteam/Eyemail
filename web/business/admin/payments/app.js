import { start, token, esc, BACKEND } from "../admin.js";
start("../");


  const PLANS = [
    { id: "basic", name: "Basic", price: 49, size: "2 GB" },
    { id: "business", name: "Business", price: 99, size: "5 GB" },
  ];

  function drawPlans(prices, current) {
    document.getElementById("plans").innerHTML = PLANS.map(p => `
      <div class="card plan${current === p.id ? " on" : ""}">
        <b>${p.name}</b>
        <div class="price">₹${prices[p.id] ?? p.price}<span>/month</span></div>
        <p class="muted">${p.size} of storage, and every address on your domain.</p>
        <button class="btn" type="button" data-buy="${p.id}">${current === p.id ? "Renew" : "Buy"}</button>
      </div>`).join("");
  }

  // Extra space is bought by the gigabyte, and it needs a plan to sit on.
  async function buyExtra() {
    const qty = Number(document.getElementById("extraQty").value || 1);
    const note = document.getElementById("extraNote");
    const btn = document.getElementById("extraBuy");
    btn.disabled = true;
    note.className = "muted";
    note.textContent = "Starting the payment…";
    try {
      const res = await fetch(`${BACKEND}/api/billing/order`, {
        method: "POST",
        headers: { "Content-Type": "application/json", Authorization: `Bearer ${await token()}` },
        body: JSON.stringify({ plan: "extra", quantity: qty }),
      });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(data.detail || "The payment could not be started.");
      if (window.Cashfree) {
        const cashfree = window.Cashfree({ mode: data.env === "production" ? "production" : "sandbox" });
        await cashfree.checkout({ paymentSessionId: data.sessionId, redirectTarget: "_modal" });
      } else {
        location.href = data.sessionId;
      }
      note.textContent = `Paid ₹${data.amount} for ${qty} GB. It shows once the provider confirms.`;
      await load();
    } catch (err) {
      note.className = "err";
      note.textContent = err.message || "The payment could not be started.";
    }
    btn.disabled = false;
  }

  document.getElementById("extraBuy").addEventListener("click", buyExtra);

  async function load() {
    const list = document.getElementById("body");
    try {
      const res = await fetch(`${BACKEND}/api/billing/status`, { headers: { Authorization: `Bearer ${await token()}` } });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(data.detail || "This account may not see payments.");

      // A business mailbox is never free, so there is no free state to show. Either a plan
      // is on, or the screen says to buy one before any address is made.
      const paid = ["basic", "business"].includes(String(data.plan || "").toLowerCase());
      const name = paid
        ? (data.plan === "basic" ? "Basic plan · ₹49" : "Business plan · ₹99")
        : "No plan yet";
      document.getElementById("planName").textContent = name;
      document.getElementById("planState").textContent = paid ? "active" : "not paid";
      document.getElementById("planEnds").textContent = data.planEndsAt ? " · ends " + data.planEndsAt.slice(0, 10) : "";
      document.getElementById("planNote").textContent = data.configured
        ? "A plan starts when the provider confirms the money. This page never grants one."
        : "Payments are not switched on yet on this server.";
      document.getElementById("extraNote").textContent = paid
        ? "Extra space adds to the pool the moment the provider confirms it."
        : "A plan must be on before extra space can be added.";
      document.getElementById("extraBuy").disabled = !paid;
      document.getElementById("planNext").textContent = paid
        ? "You can add people on the People screen."
        : "Buy a plan below first. Until then, no mailbox can be made on your domain.";

      drawPlans(data.prices || {}, data.plan);

      const last = data.last || {};
      list.innerHTML = last && last.orderId
        ? `<div class="card"><table><tr><th>Last payment</th><th>Plan</th><th>Amount</th><th>When</th></tr>
             <tr><td><code>${esc(last.orderId)}</code></td><td>${esc(last.plan)}</td><td>₹${esc(last.amount)}</td><td>${esc((last.at || "").slice(0, 10))}</td></tr></table></div>`
        : '<div class="card"><p class="muted">Nothing paid yet.</p></div>';
      document.getElementById("n").textContent = last && last.orderId ? "1" : "0";
      document.getElementById("paid").textContent = last && last.orderId ? "1" : "0";
      document.getElementById("waiting").textContent = "0";
    } catch (e) {
      list.innerHTML = `<div class="card"><p class="err">${esc(e.message || "Could not read the payments.")}</p></div>`;
    }
  }

  document.addEventListener("click", async (e) => {
    const btn = e.target.closest("[data-buy]");
    if (!btn) return;
    const plan = btn.getAttribute("data-buy");
    btn.disabled = true;
    btn.textContent = "Starting…";
    try {
      const res = await fetch(`${BACKEND}/api/billing/order`, {
        method: "POST",
        headers: { "Content-Type": "application/json", Authorization: `Bearer ${await token()}` },
        body: JSON.stringify({ plan }),
      });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(data.detail || "The payment could not be started.");
      if (typeof Cashfree === "function" && data.sessionId) {
        const cashfree = Cashfree({ mode: data.env === "production" ? "production" : "sandbox" });
        await cashfree.checkout({ paymentSessionId: data.sessionId, redirectTarget: "_modal" });
        // The provider confirms by its own message, which takes a moment. Look again, then
        // a few more times, and say what is happening instead of showing a stale screen.
        const list = document.getElementById("body");
        list.insertAdjacentHTML("afterbegin", '<div class="card"><p class="muted" id="waitPay">Checking with the provider…</p></div>');
        for (const wait of [1500, 3000, 5000, 8000]) {
          await new Promise(r => setTimeout(r, wait));
          await load();
          const now = document.getElementById("planState").textContent;
          if (now && now !== "not paid") {
            const note = document.getElementById("waitPay");
            if (note) note.textContent = "The plan is on.";
            break;
          }
        }
      } else {
        throw new Error("The payment window could not open. Try again.");
      }
    } catch (err) {
      const list = document.getElementById("body");
      list.insertAdjacentHTML("afterbegin", `<div class="card"><p class="err">${esc(err.message || "The payment could not be started.")}</p></div>`);
    } finally {
      btn.disabled = false;
      btn.textContent = "Buy";
    }
  });

  load();
