import { initializeApp } from "https://www.gstatic.com/firebasejs/10.12.2/firebase-app.js";
import { getAuth } from "https://www.gstatic.com/firebasejs/10.12.2/firebase-auth.js";
import { getFirestore } from "https://www.gstatic.com/firebasejs/10.12.2/firebase-firestore.js";

export const firebaseConfig = {
  apiKey: "AIzaSyDWGawsR7cZfC56BQcKUK6aiH_iDm8T798",
  authDomain: "eyemail-479dd.firebaseapp.com",
  projectId: "eyemail-479dd",
  storageBucket: "eyemail-479dd.firebasestorage.app",
  messagingSenderId: "1077549142789",
  appId: "1:1077549142789:web:d2875ca0607375eb8e9d6c",
  measurementId: "G-KXM2T5T5JJ"
};

export const BACKEND_URL = "https://eyemail-backend.onrender.com";
export const DOMAIN_NAME = "eyemail.in";

const app = initializeApp(firebaseConfig);
export const auth = getAuth(app);
export const db = getFirestore(app);
