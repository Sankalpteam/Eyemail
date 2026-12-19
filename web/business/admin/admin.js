// The panel's shared start: who is signed in, a token, and the way out.
//
// Every screen uses this instead of repeating the same twenty lines, so a change to how the
// panel signs in is made in one place.

import { onAuthStateChanged, signOut } from "https://www.gstatic.com/firebasejs/10.12.2/firebase-auth.js";
import { auth, BACKEND_URL } from "../../firebase-config.js";

export const BACKEND = BACKEND_URL;

let settled;
const ready = new Promise((resolve) => { settled = resolve; });

// The account sits behind one small button at the end of the menu, not spread across it.
function buildAccount() {
  const aside = document.querySelector("aside");
  if (!aside || aside.querySelector(".acct")) return;
  const foot = aside.querySelector(".foot");
  if (!foot) return;
  const button = document.createElement("button");
  button.type = "button";
  button.className = "acct";
  button.setAttribute("aria-label", "Account");
  button.innerHTML = '<svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor"'
    + ' stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="8" r="4"/>'
    + '<path d="M4 21v-1a6 6 0 0 1 6-6h4a6 6 0 0 1 6 6v1"/></svg><span>Account</span>';
  const pop = document.createElement("div");
  pop.className = "acct-pop";
  pop.hidden = true;
  pop.appendChild(foot);
  aside.appendChild(button);
  aside.appendChild(pop);
  // The panel is placed under the button in window coordinates, so no scroll container
  // and no clipping can hide it.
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
  window.addEventListener("resize", () => { if (!pop.hidden) place(); });
  document.addEventListener("click", (e) => {
    if (!pop.hidden && !pop.contains(e.target) && e.target !== button) pop.hidden = true;
  });
  document.addEventListener("keydown", (e) => {
    if (e.key === "Escape") pop.hidden = true;
  });
}

export function start(prefix = "../") {
  // Every screen opens at its top. A browser that restores the last scroll position made the
  // page appear to swing up and down as you moved between sections.
  try { if ("scrollRestoration" in history) history.scrollRestoration = "manual"; } catch (_) {}
  window.scrollTo(0, 0);
  buildAccount();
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
