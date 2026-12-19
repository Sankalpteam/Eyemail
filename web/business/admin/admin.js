// The panel's shared start: who is signed in, a token, and the way out.
//
// Every screen uses this instead of repeating the same twenty lines, so a change to how the
// panel signs in is made in one place.

import { onAuthStateChanged, signOut } from "https://www.gstatic.com/firebasejs/10.12.2/firebase-auth.js";
import { auth, BACKEND_URL } from "../../firebase-config.js";

export const BACKEND = BACKEND_URL;

let settled;
const ready = new Promise((resolve) => { settled = resolve; });

// The account panel is written into the page already, so the bar is laid out once and
// nothing shifts when this script arrives. This only makes it open and close.
function wireAccount() {
  const aside = document.querySelector("aside");
  if (!aside) return;
  const button = aside.querySelector(".acct");
  const pop = aside.querySelector(".acct-pop");
  if (!button || !pop) return;
  const foot = pop.querySelector(".foot");
  if (foot) pop.appendChild(foot);

  function place() {
    const box = button.getBoundingClientRect();
    pop.style.right = Math.max(12, window.innerWidth - box.right) + "px";
    pop.style.top = Math.round(box.bottom + 8) + "px";
    pop.style.left = "auto";
  }
  button.addEventListener("click", (e) => {
    e.stopPropagation();
    if (pop.hidden) place();
    pop.hidden = !pop.hidden;
  });
  document.addEventListener("click", (e) => {
    if (!pop.hidden && !pop.contains(e.target) && e.target !== button) pop.hidden = true;
  });
  document.addEventListener("keydown", (e) => {
    if (e.key === "Escape") pop.hidden = true;
  });
  window.addEventListener("resize", () => { if (!pop.hidden) place(); });
}

export function start(prefix = "../") {
  // Every screen opens at its top. A browser that restores the last scroll position made the
  // page appear to swing up and down as you moved between sections.
  try { if ("scrollRestoration" in history) history.scrollRestoration = "manual"; } catch (_) {}
  window.scrollTo(0, 0);
  wireAccount();
  onAuthStateChanged(auth, (user) => {
    const who = document.getElementById("who");
    if (who) who.textContent = user ? user.email : "not signed in";
    settled(user);
  });
  const out = document.getElementById("signOut");
  if (out) {
    out.addEventListener("click", async () => {
      await signOut(auth);
      location.href = `${prefix}../../auth/business/admin/login/index.html`;
    });
  }
}

export async function token() {
  const user = await ready;
  if (!user) throw new Error("Sign in with a panel account.");
  return user.getIdToken();
}

export const esc = (v) => String(v == null ? "" : v).replace(/[&<>"]/g, (c) => (
  { "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" }[c]
));
