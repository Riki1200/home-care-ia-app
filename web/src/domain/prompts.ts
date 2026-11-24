import prompts from "../../../prompts/prompts.json";
import type { AiTask } from "../ai/types";

/** Same templates as the Kotlin apps (prompts/prompts.json). */
const P = prompts;

function fill(template: string, args: Record<string, string | number>): string {
  return Object.entries(args).reduce((acc, [k, v]) => acc.split(`{${k}}`).join(String(v)), template);
}

export const Prompts = {
  TEMPERATURE_EXTRACTION: P.temperatures.extraction,
  TEMPERATURE_SUGGESTIONS: P.temperatures.suggestions,
  MAX_STEPS: P.limits.maxSteps,
  MAX_PLAN_TASKS: P.limits.maxPlanTasks,
  MAX_CHECKLIST: P.limits.maxChecklist,
  MAX_UPGRADES: P.limits.maxUpgrades,

  diagnosisSystem: (lang: string) => fill(P.diagnosis.system, { maxSteps: P.limits.maxSteps, lang }),
  diagnosisUser: (hasPhoto: boolean, note: string) =>
    fill(hasPhoto ? P.diagnosis.userPhoto : P.diagnosis.userText, { note: note.trim() }),
  labelSystem: () => P.label.system,
  labelUser: (hasPhoto: boolean, note: string) =>
    fill(hasPhoto ? P.label.userPhoto : P.label.userText, { note: note.trim() }),
  planSystem: () => fill(P.plan.system, { maxPlanTasks: P.limits.maxPlanTasks }),
  planUser: (a: { name: string; category: string; age: string; condition: string; lang: string }) => fill(P.plan.user, a),
  privacySystem: () => P.privacy.system,
  privacyUser: (text: string) => fill(P.privacy.user, { text: text.trim() }),
  repairSystem: (currency: string) => fill(P.repair.system, { currency, maxUpgrades: P.limits.maxUpgrades }),
  repairUser: (diagnosis: string, lang: string) => fill(P.repair.user, { diagnosis, lang }),
  seasonSystem: (season: string, inventory: string) =>
    fill(P.season.system, { season, inventory, maxChecklist: P.limits.maxChecklist }),
  seasonUser: (lang: string) => fill(P.season.user, { lang }),
  jsonShape: (task: AiTask) => `JSON shape: ${(P.shapes as Record<AiTask, string>)[task]}`,
  withStrictJson: (prompt: string) => `${prompt}\n${P.strictJsonSuffix}`,
  languageName: (code: string) => (code.toLowerCase().startsWith("es") ? "Spanish" : "English"),
};
