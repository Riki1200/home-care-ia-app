import { AiError, type AiEngine, type AiImage, type AiMode, type AiRequest, type AiResult } from "../ai/types";
import {
  ACTIONS, CATEGORIES, CONDITIONS, REASONS, SEVERITIES, wireOf,
  type Diagnosis, type DebugEntry, type HomeItem, type LabelReading, type PlannedTask, type PrivacyVerdict, type Settings,
} from "./models";
import { Prompts } from "./prompts";

type Json = Record<string, unknown>;
const str = (v: unknown) => (typeof v === "string" ? v.trim() : "");
const clean = (v: unknown) => {
  const s = str(v);
  return s && !["null", "unknown"].includes(s.toLowerCase()) ? s : null;
};
const pick = (o: Json, ...keys: string[]) => keys.map((k) => o[k]).find((v) => v !== undefined);

function parseJson(raw: string): Json {
  const text = raw.trim().replace(/^```(json)?/, "").replace(/```$/, "").trim();
  const value = JSON.parse(text);
  if (!value || typeof value !== "object") throw new Error("Not an object");
  return value as Json;
}

/** Validates JSON, retries once with "Return valid JSON only.", logs source + latency. */
export class StructuredAi {
  constructor(private engine: AiEngine, private log: (e: Omit<DebugEntry, "at">) => void) {}

  async run<T>(feature: string, request: AiRequest, parse: (raw: Json) => T | null): Promise<AiResult<T>> {
    let lastError: unknown = new AiError("FAILURE", "Unknown error");
    for (const attempt of [0, 1]) {
      const req = attempt === 0 ? request : { ...request, prompt: Prompts.withStrictJson(request.prompt) };
      let raw: AiResult<string>;
      try {
        raw = await this.engine.generate(req);
      } catch (e) {
        this.log({ feature, source: null, latencyMs: 0, outcome: e instanceof Error ? e.message : "error" });
        if (e instanceof AiError && e.kind === "INVALID_RESPONSE") { lastError = e; continue; }
        throw e;
      }
      let parsed: T | null = null;
      try { parsed = parse(parseJson(raw.value)); } catch { parsed = null; }
      if (parsed !== null) {
        this.log({ feature, source: raw.source, latencyMs: raw.latencyMs, outcome: "ok" });
        return { value: parsed, source: raw.source, latencyMs: raw.latencyMs };
      }
      this.log({ feature, source: raw.source, latencyMs: raw.latencyMs, outcome: "invalid JSON" });
      lastError = new AiError("INVALID_RESPONSE", "Model returned invalid JSON");
    }
    throw lastError;
  }
}

function photoMode(hasPhoto: boolean, allowPhotoToCloud: boolean, textCloudConsent: boolean): AiMode {
  if (hasPhoto && !allowPhotoToCloud) return "ONLY_ON_DEVICE";
  if (!hasPhoto && !textCloudConsent) return "ONLY_ON_DEVICE";
  return "PREFER_ON_DEVICE";
}

export function parseDiagnosis(o: Json): Diagnosis | null {
  const item = str(o.item);
  if (!item) return null;
  return {
    item,
    category: wireOf(CATEGORIES, o.category, "other"),
    condition: wireOf(CONDITIONS, o.condition, "unknown"),
    severity: wireOf(SEVERITIES, o.severity, "medium"),
    action: wireOf(ACTIONS, o.action, "monitor"),
    urgencyDays: Math.min(365, Math.max(0, Number(pick(o, "urgency_days", "urgencyDays") ?? 30) || 0)),
    diy: Boolean(o.diy),
    steps: (Array.isArray(o.steps) ? o.steps : []).map(str).filter(Boolean).slice(0, Prompts.MAX_STEPS),
    safetyNote: str(pick(o, "safety_note", "safetyNote")),
    summary: str(o.summary),
  };
}

export function parseLabel(o: Json): LabelReading | null {
  const name = clean(o.name);
  if (!name) return null;
  const year = Number(pick(o, "manufacture_year", "manufactureYear"));
  return {
    name,
    brand: clean(o.brand),
    model: clean(o.model),
    category: wireOf(CATEGORIES, o.category, "appliance"),
    manufactureYear: year >= 1950 && year <= 2100 ? year : null,
    powerInfo: clean(pick(o, "power_info", "powerInfo")),
  };
}

export function parsePlan(o: Json): PlannedTask[] | null {
  const tasks = (Array.isArray(o.tasks) ? o.tasks : [])
    .map((t: Json) => ({
      title: clean(t.title) ?? "",
      intervalDays: Math.min(3650, Math.max(1, Number(pick(t, "interval_days", "intervalDays")) || 30)),
      diy: t.diy !== false,
      why: str(t.why),
    }))
    .filter((t) => t.title)
    .slice(0, Prompts.MAX_PLAN_TASKS);
  return tasks.length ? tasks : null;
}

export function parsePrivacy(original: string, o: Json): PrivacyVerdict {
  if (o.sensitive === false) return { kind: "safe", text: original };
  return {
    kind: "sensitive",
    text: original,
    reasons: [...new Set((Array.isArray(o.reasons) ? o.reasons : []).map((r) => wireOf(REASONS, r, "other")))],
    sanitizedText: str(pick(o, "sanitized_text", "sanitizedText")) || "[REDACTED]",
  };
}

export class HomeCareAi {
  constructor(private ai: StructuredAi, private engine: AiEngine) {}

  diagnose(a: { image?: AiImage; note: string; lang: string; allowPhotoToCloud: boolean; textCloudConsent: boolean }) {
    return this.ai.run("scan", {
      task: "DIAGNOSIS",
      system: Prompts.diagnosisSystem(Prompts.languageName(a.lang)),
      prompt: Prompts.diagnosisUser(!!a.image, a.note),
      image: a.image,
      mode: photoMode(!!a.image, a.allowPhotoToCloud, a.textCloudConsent),
      temperature: Prompts.TEMPERATURE_EXTRACTION,
    }, parseDiagnosis);
  }

  readLabel(a: { image?: AiImage; note: string; allowPhotoToCloud: boolean; textCloudConsent: boolean }) {
    return this.ai.run("label", {
      task: "LABEL",
      system: Prompts.labelSystem(),
      prompt: Prompts.labelUser(!!a.image, a.note),
      image: a.image,
      mode: photoMode(!!a.image, a.allowPhotoToCloud, a.textCloudConsent),
      temperature: Prompts.TEMPERATURE_EXTRACTION,
    }, parseLabel);
  }

  plan(item: HomeItem, lang: string, textCloudConsent: boolean) {
    const year = new Date().getFullYear();
    const age = item.manufactureYear ? `${Math.max(0, year - item.manufactureYear)} years` : "unknown";
    return this.ai.run("plan", {
      task: "PLAN",
      system: Prompts.planSystem(),
      prompt: Prompts.planUser({ name: item.name, category: item.category, age, condition: item.lastCondition, lang: Prompts.languageName(lang) }),
      mode: textCloudConsent ? "PREFER_ON_DEVICE" : "ONLY_ON_DEVICE",
      temperature: Prompts.TEMPERATURE_SUGGESTIONS,
    }, parsePlan);
  }

  /** Privacy Router: ONLY_ON_DEVICE; any failure => unverified (treated as sensitive). */
  async checkPrivacy(text: string): Promise<PrivacyVerdict> {
    if (!text.trim()) return { kind: "safe", text };
    try {
      const r = await this.ai.run("privacy", {
        task: "PRIVACY",
        system: Prompts.privacySystem(),
        prompt: Prompts.privacyUser(text),
        mode: "ONLY_ON_DEVICE",
        temperature: Prompts.TEMPERATURE_EXTRACTION,
      }, (o) => parsePrivacy(text, o));
      return r.value;
    } catch {
      return { kind: "unverified", text };
    }
  }

  /** CloudGate: decides whether a TEXT request may use the cloud (photos never come here). */
  async decide(text: string, settings: Settings, preferCloud = false): Promise<GateDecision> {
    const onDevice = (await this.engine.onDeviceStatus()) === "AVAILABLE";
    if (settings.inference === "ON_DEVICE_ONLY") return onDevice ? { kind: "onDevice" } : { kind: "blocked" };
    if (onDevice && !preferCloud) return { kind: "onDevice" };
    const verdict = await this.checkPrivacy(text);
    return settings.inference === "CLOUD_ALLOWED" && verdict.kind === "safe"
      ? { kind: "cloud", text: verdict.text }
      : { kind: "consent", verdict };
  }
}

export type GateDecision =
  | { kind: "onDevice" }
  | { kind: "cloud"; text: string }
  | { kind: "consent"; verdict: PrivacyVerdict }
  | { kind: "blocked" };

export function userMessage(e: unknown, hadPhoto: boolean): string {
  if (e instanceof AiError) {
    switch (e.kind) {
      case "ON_DEVICE_UNAVAILABLE":
        return hadPhoto
          ? "The on-device model isn't available here, and photos are never sent to the cloud. Remove the photo and describe the problem, or allow photos to the cloud in Settings."
          : "On-device AI isn't available and Settings are set to \"On-device only\".";
      case "INVALID_RESPONSE":
        return "The AI couldn't produce a valid answer. Please try again.";
      case "NOT_CONFIGURED":
        return "Firebase isn't configured for this build, so the cloud model can't be used.";
    }
  }
  const text = e instanceof Error ? e.message : String(e);
  if (/prepayment|credits are depleted|billing|RESOURCE_EXHAUSTED|quota|429|403|App Check|PERMISSION_DENIED/i.test(text)) {
    return "The cloud model isn't available right now (service setup, quota or billing). On-device features keep working.";
  }
  return "Something went wrong. Check your connection and try again.";
}
