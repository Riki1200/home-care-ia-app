import { AiError, type AiEngine, type AiImage, type AiMode, type AiRequest, type AiResult } from "../ai/types";
import {
  ACTIONS, CATEGORIES, CONDITIONS, PRIORITIES, REASONS, RECOMMENDATIONS, SEASON_INFO, SEVERITIES, wireOf,
  type ChecklistItem, type Diagnosis, type DebugEntry, type HomeItem, type LabelReading, type PlannedTask, type PrivacyVerdict,
  type RepairAdvice, type RepairSubject, type Season, type Settings,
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

/** Server-side switches (Firebase Remote Config on the web; see firebase/remoteConfig.ts). */
export interface AiConfig {
  /** Kill switch: false makes every feature run on-device only. */
  cloudEnabled: () => boolean;
}

/** Validates JSON, retries once with "Return valid JSON only.", logs source + latency. */
export class StructuredAi {
  constructor(
    private engine: AiEngine,
    private log: (e: Omit<DebugEntry, "at">) => void,
    private config: AiConfig = { cloudEnabled: () => true },
  ) {}

  async run<T>(feature: string, request: AiRequest, parse: (raw: Json) => T | null): Promise<AiResult<T>> {
    let lastError: unknown = new AiError("FAILURE", "Unknown error");
    for (const attempt of [0, 1]) {
      const base: AiRequest = this.config.cloudEnabled() ? request : { ...request, mode: "ONLY_ON_DEVICE" };
      const req = attempt === 0 ? base : { ...base, prompt: Prompts.withStrictJson(base.prompt) };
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

export function parseRepair(o: Json): RepairAdvice | null {
  const reasoning = clean(o.reasoning);
  if (!reasoning) return null;
  return {
    recommendation: wireOf(RECOMMENDATIONS, o.recommendation, "monitor"),
    repairCostRange: clean(pick(o, "repair_cost_range", "repairCostRange")) ?? "Not estimated",
    replaceCostRange: clean(pick(o, "replace_cost_range", "replaceCostRange")) ?? "Not estimated",
    reasoning,
    upgrades: (Array.isArray(o.upgrades) ? o.upgrades : [])
      .map((u: Json) => ({ title: clean(u.title) ?? "", benefit: str(u.benefit) }))
      .filter((u) => u.title)
      .slice(0, Prompts.MAX_UPGRADES),
    safety: clean(o.safety) ?? "",
  };
}

const PRIORITY_ORDER = { high: 0, medium: 1, low: 2 } as const;

export function parseChecklist(o: Json): ChecklistItem[] | null {
  const seen = new Set<string>();
  const items = (Array.isArray(o.checklist) ? o.checklist : [])
    .map((c: Json) => ({
      title: clean(c.title) ?? "",
      priority: wireOf(PRIORITIES, c.priority, "medium"),
      itemRef: clean(pick(c, "item_ref", "itemRef")),
    }))
    .filter((c) => c.title && !seen.has(c.title.toLowerCase()) && seen.add(c.title.toLowerCase()))
    .sort((a, b) => PRIORITY_ORDER[a.priority] - PRIORITY_ORDER[b.priority])
    .slice(0, Prompts.MAX_CHECKLIST);
  return items.length ? items : null;
}

const ageOf = (item: HomeItem, year: number) => (item.manufactureYear ? Math.max(0, year - item.manufactureYear) : null);

/** Short, non-identifying inventory description for Season Mode: names and categories only. */
export function inventorySummary(items: HomeItem[], year = new Date().getFullYear()): string {
  if (!items.length) return "no items recorded yet";
  return items.slice(0, 20).map((i) => {
    const age = ageOf(i, year);
    return `${i.name} (${[i.category, age !== null ? `${age} years old` : null].filter(Boolean).join(", ")})`;
  }).join("; ");
}

export const repairSubject = {
  fromDiagnosis: (d: Diagnosis): RepairSubject => ({
    title: d.item.charAt(0).toUpperCase() + d.item.slice(1),
    text: [d.item, `category ${d.category}`, `condition ${d.condition}`, `severity ${d.severity}`, `suggested action ${d.action}`, d.summary.trim()]
      .filter(Boolean).join("; "),
  }),
  fromItem: (i: HomeItem, year = new Date().getFullYear()): RepairSubject => {
    const age = ageOf(i, year);
    return {
      title: i.name,
      text: [i.name, `category ${i.category}`, age !== null ? `${age} years old` : null, `last condition ${i.lastCondition}`, i.powerInfo ? `power ${i.powerInfo}` : null]
        .filter(Boolean).join("; "),
    };
  },
};

export class HomeCareAi {
  constructor(private ai: StructuredAi, private engine: AiEngine, private config: AiConfig = { cloudEnabled: () => true }) {}

  /** 5.5 Repair or Replace? PREFER_IN_CLOUD, text only; without consent it runs on-device only. */
  repairOrReplace(text: string, currency: string, lang: string, cloud: boolean) {
    return this.ai.run("repair", {
      task: "REPAIR_OR_REPLACE",
      system: Prompts.repairSystem(currency),
      prompt: Prompts.repairUser(text.trim(), Prompts.languageName(lang)),
      mode: cloud ? "PREFER_IN_CLOUD" : "ONLY_ON_DEVICE",
      temperature: Prompts.TEMPERATURE_SUGGESTIONS,
    }, parseRepair);
  }

  /** 5.6 Season Mode. PREFER_IN_CLOUD, falls back to on-device; without consent on-device only. */
  seasonChecklist(season: Season, inventory: string, lang: string, cloud: boolean) {
    return this.ai.run("season", {
      task: "SEASON",
      system: Prompts.seasonSystem(SEASON_INFO[season].wire, inventory),
      prompt: Prompts.seasonUser(Prompts.languageName(lang)),
      mode: cloud ? "PREFER_IN_CLOUD" : "ONLY_ON_DEVICE",
      temperature: Prompts.TEMPERATURE_SUGGESTIONS,
    }, parseChecklist);
  }

  async onDeviceAvailable() {
    return (await this.engine.onDeviceStatus()) === "AVAILABLE";
  }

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
    // The Remote Config kill switch behaves like the user's "On-device only" setting.
    if (settings.inference === "ON_DEVICE_ONLY" || !this.config.cloudEnabled()) return onDevice ? { kind: "onDevice" } : { kind: "blocked" };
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
