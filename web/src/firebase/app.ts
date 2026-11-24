import { initializeApp, type FirebaseApp } from "firebase/app";
import { initializeAppCheck, ReCaptchaEnterpriseProvider } from "firebase/app-check";

const config = {
  apiKey: import.meta.env.VITE_FIREBASE_API_KEY,
  authDomain: import.meta.env.VITE_FIREBASE_AUTH_DOMAIN,
  projectId: import.meta.env.VITE_FIREBASE_PROJECT_ID,
  storageBucket: import.meta.env.VITE_FIREBASE_STORAGE_BUCKET,
  messagingSenderId: import.meta.env.VITE_FIREBASE_MESSAGING_SENDER_ID,
  appId: import.meta.env.VITE_FIREBASE_APP_ID,
};

export const isFirebaseConfigured = Boolean(config.apiKey && config.projectId && config.appId);

declare global {
  // eslint-disable-next-line no-var
  var FIREBASE_APPCHECK_DEBUG_TOKEN: boolean | string | undefined;
}

let app: FirebaseApp | null = null;

/**
 * Initializes Firebase + App Check (mandatory for Firebase AI Logic).
 * In dev, the App Check debug provider is enabled: the browser console prints
 * `AppCheck debug token: "..."` — register it in Firebase console > App Check > Manage debug tokens.
 * Never add localhost to the reCAPTCHA allowed domains.
 */
export function getFirebaseApp(): FirebaseApp | null {
  if (app || !isFirebaseConfigured) return app;

  if (import.meta.env.DEV) {
    self.FIREBASE_APPCHECK_DEBUG_TOKEN = import.meta.env.VITE_APPCHECK_DEBUG_TOKEN || true;
  }

  app = initializeApp(config);

  const siteKey = import.meta.env.VITE_RECAPTCHA_ENTERPRISE_SITE_KEY;
  if (siteKey || import.meta.env.DEV) {
    initializeAppCheck(app, {
      provider: new ReCaptchaEnterpriseProvider(siteKey ?? "debug-only"),
      isTokenAutoRefreshEnabled: true,
    });
  } else {
    console.warn("[Home Care] VITE_RECAPTCHA_ENTERPRISE_SITE_KEY missing: App Check not initialized.");
  }
  return app;
}
