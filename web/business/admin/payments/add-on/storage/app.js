import { start, token, esc, BACKEND } from "../../../admin.js";
start("../../");

// The add-on sells one thing: gigabytes. There is no plan here, and no term.
const PRICE_PER_GB = 19;
const gb = document.getElementById("gb");
const total = document.getElementById("total");
const note = document.getElementById("note");
const buy = document.getElementById("buy");
let paid = false;

const money = (n) => "₹" + Number(n).toLocaleString("en-IN");
const size = (bytes) => {
  const v = Number(bytes || 0);
  if (v >= 1024 ** 3) return (v / 1024 ** 3).toFixed(2) + " GB";
  if (v >= 1024 ** 2) return (v / 1024 ** 2).toFixed(1) + " MB";
  return Math.round(v / 1024) + " KB";
};

// The total is written as the number changes, so nobody has to work it out.
function paint() {
  const n = Math.max(1, Math.min(50, Number(gb.value || 1)));
  total.textContent = money(n * PRICE_PER_GB);
  buy.disabled = !paid;
}
gb.addEventListener("input", paint);
gb.addEventListener("change", paint);

async function load() {
  try {
    const res = await fetch(`${BACKEND}/api/billing/status`, { headers: { Authorization: `Bearer ${await token()}` } });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(data.detail || "This account may not see payments.");
    paid = ["basic", "business"].includes(String(data.plan || "").toLowerCase());
    document.getElementById("nowLimit").textContent = data.storageLimitBytes
      ? `Your limit now: ${size(data.storageLimitBytes)}.`
      : "";
    note.textContent = paid ? "" : "Buy a plan first. Extra space cannot sit on nothing.";
    paint();
  } catch (e) {
    note.className = "err";
    note.textContent = e.message || "Could not read payments.";
  }
}

buy.addEventListener("click", async () => {
  buy.disabled = true;
  note.className = "muted";
  note.textContent = "Starting the payment…";
  try {
    const quantity = Math.max(1, Math.min(50, Number(gb.value || 1)));
    const res = await fetch(`${BACKEND}/api/billing/order`, {
      method: "POST",
      headers: { "Content-Type": "application/json", Authorization: `Bearer ${await token()}` },
      body: JSON.stringify({ plan: "extra", quantity }),
    });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(data.detail || "The payment could not be started.");
    if (window.Cashfree) {
      const cashfree = window.Cashfree({ mode: data.env === "production" ? "production" : "sandbox" });
      await cashfree.checkout({ paymentSessionId: data.sessionId, redirectTarget: "_modal" });
    } else {
      location.href = data.sessionId;
    }
    note.textContent = `Paid ${money(data.amount)} for ${quantity} GB. It shows once the provider confirms.`;
    for (const wait of [1500, 3000, 5000]) {
      await new Promise(r => setTimeout(r, wait));
      await load();
    }
  } catch (err) {
    note.className = "err";
    note.textContent = err.message || "The payment could not be started.";
  }
  buy.disabled = false;
});

paint();
load();
