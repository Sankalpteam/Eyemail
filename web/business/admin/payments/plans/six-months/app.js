import { start, token, esc, BACKEND } from "../../../admin.js";
start("../../");

// One term, one file. This page sells 6 months plans only, so a price or a length
// change here cannot touch the other two.
const TERM = "six-months";
const MONTHS = 6;
const PLANS = [
  { id: "basic", name: "Basic", price: 49, size: "2 GB" },
  { id: "business", name: "Business", price: 99, size: "5 GB" },
];

const money = (n) => "₹" + Number(n).toLocaleString("en-IN");

function drawPlans(prices, current) {
  document.getElementById("plans").innerHTML = PLANS.map(p => {
    const monthly = Number(prices[p.id] ?? p.price);
    const total = monthly * MONTHS;
    return `
      <div class="card plan${current === p.id ? " on" : ""}">
        <b>${p.name}</b>
        <div class="price">${money(total)}<span> for ${MONTHS} month${MONTHS > 1 ? "s" : ""}</span></div>
        <p class="muted">${p.size} of storage, and every address on your domain.</p>
        <p class="muted">${money(monthly)} a month × ${MONTHS}</p>
        <button class="btn" type="button" data-buy="${p.id}">${current === p.id ? "Renew" : "Buy"}</button>
      </div>`;
  }).join("");
}

async function load() {
  try {
    const res = await fetch(`${BACKEND}/api/billing/status`, { headers: { Authorization: `Bearer ${await token()}` } });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(data.detail || "This account may not see payments.");
    const paid = ["basic", "business"].includes(String(data.plan || "").toLowerCase());
    document.getElementById("planName").textContent = paid
      ? (data.plan === "basic" ? "Basic plan · ₹49" : "Business plan · ₹99") : "No plan yet";
    document.getElementById("planState").textContent = paid ? "active" : "not paid";
    document.getElementById("planEnds").textContent = data.planEndsAt ? " · ends " + String(data.planEndsAt).slice(0, 10) : "";
    document.getElementById("planNote").textContent = data.configured
      ? "A plan starts when the provider confirms the money. This page never grants one."
      : "Payments are not switched on yet on this server.";
    document.getElementById("planNext").textContent = paid
      ? "You can add people on the People screen."
      : "Buy a plan here first. Until then, no mailbox can be made on your domain.";
    drawPlans(data.prices || {}, data.plan);
    const orders = data.orders || [];
    document.getElementById("body").innerHTML = orders.length
      ? `<div class="card"><table><tr><th>Order</th><th>Plan</th><th>Amount</th><th>State</th></tr>${orders.slice(0, 8).map(o =>
          `<tr><td><code>${esc(o.orderId)}</code></td><td>${esc(o.plan)}</td><td>${money(o.amount)}</td><td>${esc(o.status)}</td></tr>`).join("")}</table></div>`
      : '<div class="card"><p class="muted">Nothing paid yet.</p></div>';
  } catch (e) {
    document.getElementById("body").innerHTML = `<div class="card"><p class="err">${esc(e.message || "Could not read payments.")}</p></div>`;
  }
}

document.getElementById("plans").addEventListener("click", async (e) => {
  const btn = e.target.closest("[data-buy]");
  if (!btn) return;
  btn.disabled = true;
  const note = document.getElementById("planNote");
  note.textContent = "Starting the payment…";
  try {
    const res = await fetch(`${BACKEND}/api/billing/order`, {
      method: "POST",
      headers: { "Content-Type": "application/json", Authorization: `Bearer ${await token()}` },
      body: JSON.stringify({ plan: btn.getAttribute("data-buy"), term: TERM }),
    });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(data.detail || "The payment could not be started.");
    if (window.Cashfree) {
      const cashfree = window.Cashfree({ mode: data.env === "production" ? "production" : "sandbox" });
      await cashfree.checkout({ paymentSessionId: data.sessionId, redirectTarget: "_modal" });
    } else {
      location.href = data.sessionId;
    }
    for (const wait of [1500, 3000, 5000]) {
      await new Promise(r => setTimeout(r, wait));
      await load();
    }
  } catch (err) {
    note.className = "err";
    note.textContent = err.message || "The payment could not be started.";
  }
  btn.disabled = false;
});

load();
