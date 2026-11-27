import { useSyncExternalStore } from "react";
import type { AiImage, AiResult, AiSource } from "../ai/types";
import { userMessage } from "../domain/logics";
import type { Diagnosis, HomeItem, LabelReading, PlannedTask, PrivacyVerdict } from "../domain/models";
import { homeCareAi } from "../services";
import { store } from "./store";

/**
 * Work in progress, kept outside the pages and saved in this browser: drafts, AI requests that
 * are running, results not yet saved and the open tab. Switching tabs, reloading or closing the
 * page never loses an operation; a request that was running resumes when the app opens again.
 * Mirrors ScanSession / HomeSession in the Kotlin app.
 */

export type Tab = "scan" | "home" | "tasks" | "seasons" | "settings";
export type Photo = { image: AiImage; previewUrl: string };
export type Msg = { text: string; tone: "brand" | "critical" };
/** A request that has started and not finished. `routed` is false until the Privacy Router decided. */
type Pending = { text: string; cloud: boolean; routed: boolean };
export type ConsentFor = { kind: "label" } | { kind: "plan"; itemId: string };

export interface ScanSession {
  photo: Photo | null;
  note: string;
  result: AiResult<Diagnosis> | null;
  message: Msg | null;
  consent: PrivacyVerdict | null;
  saved: { item: boolean; task: boolean };
  pending: Pending | null;
}

export interface HomeSession {
  adding: boolean;
  draft: { photo: AiImage | null; text: string; reading: { value: LabelReading; source: AiSource } | null; error: string | null };
  pendingLabel: Pending | null;
  pendingPlan: (Pending & { itemId: string }) | null;
  plan: { itemId: string; tasks: PlannedTask[]; source: AiSource; selected: number[] } | null;
  consent: { verdict: PrivacyVerdict; for: ConsentFor } | null;
  message: string | null;
}

interface Session {
  tab: Tab;
  scan: ScanSession;
  home: HomeSession;
}

const KEY = "homecare:session:v1";
const emptyScan = (): ScanSession =>
  ({ photo: null, note: "", result: null, message: null, consent: null, saved: { item: false, task: false }, pending: null });
const emptyDraft = (): HomeSession["draft"] => ({ photo: null, text: "", reading: null, error: null });
const emptyHome = (): HomeSession =>
  ({ adding: false, draft: emptyDraft(), pendingLabel: null, pendingPlan: null, plan: null, consent: null, message: null });

function load(): Session {
  try {
    const raw = localStorage.getItem(KEY);
    if (raw) {
      const s = JSON.parse(raw) as Partial<Session>;
      return {
        tab: s.tab ?? "scan",
        scan: { ...emptyScan(), ...s.scan },
        home: { ...emptyHome(), ...s.home, draft: { ...emptyDraft(), ...s.home?.draft } },
      };
    }
  } catch {
    /* storage unavailable or corrupt: start fresh */
  }
  return { tab: "scan", scan: emptyScan(), home: emptyHome() };
}

let session = load();
const listeners = new Set<() => void>();

function save() {
  try {
    localStorage.setItem(KEY, JSON.stringify(session));
  } catch {
    // Over the storage quota: keep everything except the photos.
    try {
      localStorage.setItem(KEY, JSON.stringify({
        ...session,
        scan: { ...session.scan, photo: null },
        home: { ...session.home, draft: { ...session.home.draft, photo: null } },
      }));
    } catch {
      /* ignore */
    }
  }
}

function setScan(patch: Partial<ScanSession>) {
  session = { ...session, scan: { ...session.scan, ...patch } };
  save();
  listeners.forEach((l) => l());
}

function setHome(patch: Partial<HomeSession>) {
  session = { ...session, home: { ...session.home, ...patch } };
  save();
  listeners.forEach((l) => l());
}

const setDraft = (patch: Partial<HomeSession["draft"]>) => setHome({ draft: { ...session.home.draft, ...patch } });

export function useSession<T>(selector: (s: Session) => T): T {
  return useSyncExternalStore(
    (l) => { listeners.add(l); return () => listeners.delete(l); },
    () => selector(session),
  );
}

const BLOCKED = "The on-device model isn't available and AI processing is set to On-device only.";
const itemText = (item: HomeItem) => `${item.name}, ${item.category}, ${item.lastCondition}`;

// ---- Scan -----------------------------------------------------------------------------------

async function routeScan(note: string) {
  setScan({ pending: { text: note, cloud: false, routed: false } });
  const d = await homeCareAi.decide(note, store.get().settings);
  if (d.kind === "onDevice") return runScan(note, false);
  if (d.kind === "cloud") return runScan(d.text, true);
  if (d.kind === "consent") setScan({ pending: null, consent: d.verdict });
  else setScan({ pending: null, message: { text: BLOCKED, tone: "critical" } });
}

async function runScan(note: string, cloud: boolean) {
  const job: Pending = { text: note, cloud, routed: true };
  setScan({ pending: job });
  const photo = session.scan.photo;
  const settings = store.get().settings;
  try {
    const result = await homeCareAi.diagnose({
      image: photo?.image, note, lang: settings.languageCode, allowPhotoToCloud: settings.allowPhotosToCloud, textCloudConsent: cloud,
    });
    if (session.scan.pending === job) setScan({ pending: null, result });
  } catch (e) {
    if (session.scan.pending === job) setScan({ pending: null, message: { text: userMessage(e, !!photo), tone: "critical" } });
  }
}

// ---- Home -----------------------------------------------------------------------------------

async function routeLabel(text: string) {
  setHome({ pendingLabel: { text, cloud: false, routed: false } });
  const d = await homeCareAi.decide(text, store.get().settings);
  if (d.kind === "onDevice") return runLabel(text, false);
  if (d.kind === "cloud") return runLabel(d.text, true);
  if (d.kind === "consent") setHome({ pendingLabel: null, consent: { verdict: d.verdict, for: { kind: "label" } } });
  else { setHome({ pendingLabel: null }); setDraft({ error: BLOCKED }); }
}

async function runLabel(text: string, cloud: boolean) {
  const job: Pending = { text, cloud, routed: true };
  setHome({ pendingLabel: job });
  const photo = session.home.draft.photo;
  try {
    const r = await homeCareAi.readLabel({
      image: photo ?? undefined, note: text, allowPhotoToCloud: store.get().settings.allowPhotosToCloud, textCloudConsent: cloud,
    });
    // Dropped if the user closed the dialog meanwhile.
    if (session.home.pendingLabel === job) { setHome({ pendingLabel: null }); setDraft({ reading: { value: r.value, source: r.source } }); }
  } catch (e) {
    if (session.home.pendingLabel === job) { setHome({ pendingLabel: null }); setDraft({ error: userMessage(e, !!photo) }); }
  }
}

async function routePlan(itemId: string) {
  const item = store.get().items.find((i) => i.id === itemId);
  if (!item) return setHome({ pendingPlan: null });
  setHome({ pendingPlan: { itemId, text: itemText(item), cloud: false, routed: false } });
  const d = await homeCareAi.decide(itemText(item), store.get().settings);
  if (d.kind === "onDevice") return runPlan(itemId, false);
  if (d.kind === "cloud") return runPlan(itemId, true);
  if (d.kind === "consent") setHome({ pendingPlan: null, consent: { verdict: d.verdict, for: { kind: "plan", itemId } } });
  else setHome({ pendingPlan: null, message: BLOCKED });
}

async function runPlan(itemId: string, cloud: boolean) {
  const item = store.get().items.find((i) => i.id === itemId);
  if (!item) return setHome({ pendingPlan: null });
  const job = { itemId, text: itemText(item), cloud, routed: true };
  setHome({ pendingPlan: job });
  try {
    const r = await homeCareAi.plan(item, store.get().settings.languageCode, cloud);
    if (session.home.pendingPlan === job) {
      setHome({ pendingPlan: null, plan: { itemId, tasks: r.value, source: r.source, selected: r.value.map((_, i) => i) } });
    }
  } catch (e) {
    if (session.home.pendingPlan === job) setHome({ pendingPlan: null, message: userMessage(e, false) });
  }
}

// ---- Public API -----------------------------------------------------------------------------

export const sessions = {
  setTab: (tab: Tab) => { session = { ...session, tab }; save(); listeners.forEach((l) => l()); },

  scan: {
    setPhoto: (photo: Photo | null) => setScan({ photo, result: photo ? null : session.scan.result, message: null }),
    setNote: (note: string) => setScan({ note }),
    analyze: () => {
      const s = session.scan;
      if (s.pending || s.consent || (!s.photo && !s.note.trim())) return;
      setScan({ result: null, message: null, saved: { item: false, task: false } });
      // Photos never go through the cloud gate: they follow the "photos to cloud" setting.
      if (s.photo) void runScan(s.note, false);
      else void routeScan(s.note);
    },
    consentSend: (text: string) => { setScan({ consent: null }); void runScan(text, true); },
    consentKeep: (message: string) => setScan({ consent: null, message: { text: message, tone: "brand" } }),
    dismiss: () => setScan({ message: null }),
    addTask: () => { const r = session.scan.result; if (r) { store.addTaskFromDiagnosis(r.value); setScan({ saved: { ...session.scan.saved, task: true } }); } },
    saveItem: () => { const r = session.scan.result; if (r) { store.saveFromDiagnosis(r.value); setScan({ saved: { ...session.scan.saved, item: true } }); } },
    startOver: () => { if (!session.scan.pending) setScan(emptyScan()); },
  },

  home: {
    openAdd: () => setHome({ adding: true }),
    closeAdd: () => setHome({
      adding: false, draft: emptyDraft(), pendingLabel: null,
      consent: session.home.consent?.for.kind === "label" ? null : session.home.consent,
    }),
    setLabelPhoto: (photo: AiImage) => setDraft({ photo }),
    setLabelText: (text: string) => setDraft({ text }),
    readLabel: () => {
      const { draft, pendingLabel } = session.home;
      if (pendingLabel || (!draft.photo && !draft.text.trim())) return;
      setDraft({ error: null });
      if (draft.photo) void runLabel(draft.text, false);
      else void routeLabel(draft.text);
    },
    editLabel: (value: LabelReading) => { const r = session.home.draft.reading; if (r) setDraft({ reading: { ...r, value } }); },
    saveLabel: (value: LabelReading) => {
      store.saveFromLabel(value);
      setHome({ adding: false, draft: emptyDraft(), message: "Item saved." });
    },
    generatePlan: (itemId: string) => { if (!session.home.pendingPlan) void routePlan(itemId); },
    togglePlanTask: (index: number) => {
      const p = session.home.plan;
      if (p) setHome({ plan: { ...p, selected: p.selected.includes(index) ? p.selected.filter((i) => i !== index) : [...p.selected, index].sort((a, b) => a - b) } });
    },
    acceptPlan: () => {
      const p = session.home.plan;
      if (!p) return;
      const tasks = p.selected.map((i) => p.tasks[i]).filter(Boolean);
      store.addPlannedTasks(p.itemId, tasks);
      setHome({ plan: null, message: `${tasks.length} tasks added to your plan.` });
    },
    discardPlan: () => setHome({ plan: null }),
    consentSend: (text: string) => {
      const target = session.home.consent?.for;
      setHome({ consent: null });
      if (target?.kind === "label") void runLabel(text, true);
      else if (target?.kind === "plan") void runPlan(target.itemId, true);
    },
    consentKeep: (message: string) => setHome({ consent: null, message }),
    setMessage: (message: string | null) => setHome({ message }),
  },
};

/** Continues requests that were running when the page was closed or reloaded. Call once at startup. */
export function resumePendingWork() {
  const { scan, home } = session;
  if (scan.pending) void (scan.pending.routed ? runScan(scan.pending.text, scan.pending.cloud) : routeScan(scan.pending.text));
  if (home.pendingLabel) void (home.pendingLabel.routed ? runLabel(home.pendingLabel.text, home.pendingLabel.cloud) : routeLabel(home.pendingLabel.text));
  if (home.pendingPlan) void (home.pendingPlan.routed ? runPlan(home.pendingPlan.itemId, home.pendingPlan.cloud) : routePlan(home.pendingPlan.itemId));
}
