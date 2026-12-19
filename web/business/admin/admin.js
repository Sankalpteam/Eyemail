// The panel's shared start: who is signed in, a token, and the way out.
//
// Every screen uses this instead of repeating the same twenty lines, so a change to how the
// panel signs in is made in one place.

import { onAuthStateChanged, signOut } from "https://www.gstatic.com/firebasejs/10.12.2/firebase-auth.js";
import { auth, BACKEND_URL } from "../../firebase-config.js";

export const BACKEND = BACKEND_URL;

let settled;
const ready = new Promise((resolve) => { settled = resolve; });

export function start(prefix = "../") {
  onAuthStateChanged(auth, (user) => {
    const who = document.getElementById("who");
    if (who) who.textContent = user ? user.email : "not signed in";
    settled(user);
  });
  const out = document.getElementById("signOut");
  if (out) {
    out.addEventListener("click", async () => {
      await signOut(auth);
      location.href = `${prefix}../../auth/business/admin/login/`;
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
