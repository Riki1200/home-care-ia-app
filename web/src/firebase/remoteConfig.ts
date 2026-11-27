import { fetchAndActivate, getRemoteConfig, getValue, type RemoteConfig } from "firebase/remote-config";
import { DEFAULT_CLOUD_MODEL } from "../ai/webAiEngine";
import { getFirebaseApp } from "./app";

/**
 * Firebase Remote Config switches for the AI features (same keys as the Kotlin apps):
 * - cloud_model_name: cloud model for Firebase AI Logic.
 * - cloud_enabled: "false" makes every feature run on-device only.
 * Defaults apply offline, before the first fetch, or when Firebase isn't configured.
 */
let rc: RemoteConfig | null = null;

export function initRemoteConfig() {
  const app = getFirebaseApp();
  if (!app || rc) return;
  try {
    rc = getRemoteConfig(app);
    rc.settings.minimumFetchIntervalMillis = import.meta.env.DEV ? 10_000 : 3_600_000;
    rc.defaultConfig = { cloud_model_name: DEFAULT_CLOUD_MODEL, cloud_enabled: "true" };
    fetchAndActivate(rc).catch(() => { /* keep defaults */ });
  } catch {
    rc = null;
  }
}

const read = (key: string) => {
  try {
    return rc ? getValue(rc, key).asString().trim() : "";
  } catch {
    return "";
  }
};

export const aiConfig = {
  cloudModelName: () => read("cloud_model_name") || DEFAULT_CLOUD_MODEL,
  cloudEnabled: () => read("cloud_enabled").toLowerCase() !== "false",
};
