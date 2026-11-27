import type { AiSource } from "../ai/types";

export const CATEGORIES = ["appliance", "plumbing", "electrical", "hvac", "structure", "roof", "furniture", "vehicle", "garden", "other"] as const;
export const CONDITIONS = ["good", "worn", "dirty", "damaged", "failing", "unknown"] as const;
export const SEVERITIES = ["low", "medium", "high", "urgent"] as const;
export const ACTIONS = ["monitor", "clean", "repair", "replace", "call_pro"] as const;
export const REASONS = ["address", "person", "id_number", "valuables", "security", "health", "other"] as const;

export type Category = (typeof CATEGORIES)[number];
export type Condition = (typeof CONDITIONS)[number];
export type Severity = (typeof SEVERITIES)[number];
export type CareAction = (typeof ACTIONS)[number];
export type SensitiveReason = (typeof REASONS)[number];

export function wireOf<T extends string>(values: readonly T[], value: unknown, fallback: T): T {
  const v = typeof value === "string" ? value.trim().toLowerCase() : "";
  return (values as readonly string[]).includes(v) ? (v as T) : fallback;
}

export interface Diagnosis {
  item: string;
  category: Category;
  condition: Condition;
  severity: Severity;
  action: CareAction;
  urgencyDays: number;
  diy: boolean;
  steps: string[];
  safetyNote: string;
  summary: string;
}

export interface HomeItem {
  id: string;
  name: string;
  brand: string | null;
  model: string | null;
  category: Category;
  manufactureYear: number | null;
  powerInfo: string | null;
  lastCondition: Condition;
}

export type LabelReading = Omit<HomeItem, "id" | "lastCondition">;

export interface PlannedTask {
  title: string;
  intervalDays: number;
  diy: boolean;
  why: string;
}

export interface CareTask extends PlannedTask {
  id: string;
  itemId: string | null;
  /** ISO date (YYYY-MM-DD), local time. */
  nextDue: string;
  lastDone: string | null;
  completed: boolean;
}

export type PrivacyVerdict =
  | { kind: "safe"; text: string }
  | { kind: "sensitive"; text: string; reasons: SensitiveReason[]; sanitizedText: string }
  | { kind: "unverified"; text: string };

export interface DebugEntry {
  feature: string;
  source: AiSource | null;
  latencyMs: number;
  outcome: string;
  at: number;
}

export type InferencePreference = "AUTO" | "ON_DEVICE_ONLY" | "CLOUD_ALLOWED";

export interface Settings {
  inference: InferencePreference;
  allowPhotosToCloud: boolean;
  languageCode: "en" | "es";
  currency: string;
  showDebug: boolean;
  onboarded: boolean;
}

export type TaskEventType = "CREATED" | "DONE" | "SNOOZED" | "REMOVED";

/** One entry in a task's history (kept after the task is removed). */
export interface TaskEvent {
  id: string;
  taskId: string;
  itemId: string | null;
  type: TaskEventType;
  /** ISO date (YYYY-MM-DD). */
  date: string;
  title: string;
}

// ---- Repair or Replace? (cloud preferred, text only) ------------------------------------------

export const RECOMMENDATIONS = ["repair", "replace", "monitor"] as const;
export type RepairRecommendation = (typeof RECOMMENDATIONS)[number];

export interface RepairAdvice {
  recommendation: RepairRecommendation;
  repairCostRange: string;
  replaceCostRange: string;
  reasoning: string;
  upgrades: { title: string; benefit: string }[];
  safety: string;
}

/** What the advice is about. `text` is the only thing that may leave the device (never a photo). */
export interface RepairSubject {
  title: string;
  text: string;
}

// ---- Season Mode (cloud preferred, falls back to on-device) -----------------------------------

export const SEASONS = ["HURRICANE", "RAINY", "POWER_OUTAGE"] as const;
export type Season = (typeof SEASONS)[number];
export const SEASON_INFO: Record<Season, { wire: string; title: string; blurb: string }> = {
  HURRICANE: { wire: "hurricane season", title: "Hurricane", blurb: "Secure the house, store water and protect power before a storm." },
  RAINY: { wire: "rainy season", title: "Rainy season", blurb: "Keep water out: roof, gutters, drains and damp-prone areas." },
  POWER_OUTAGE: { wire: "long power outages", title: "Power outage", blurb: "Backup power, food safety and appliances during blackouts." },
};

export const PRIORITIES = ["high", "medium", "low"] as const;
export type Priority = (typeof PRIORITIES)[number];

export interface ChecklistItem {
  title: string;
  priority: Priority;
  /** Name of the inventory item this step is about, if any. */
  itemRef: string | null;
}
