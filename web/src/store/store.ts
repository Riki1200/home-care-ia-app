import { useSyncExternalStore } from "react";
import { DUE_OFFSETS, demoHome } from "../domain/demoHome";
import type { CareTask, DebugEntry, Diagnosis, HomeItem, LabelReading, PlannedTask, Settings } from "../domain/models";
import { TaskScheduler, addDays, today } from "../domain/scheduler";

/** Local-first store: everything stays in this browser (text only; photos are never stored). */
interface State {
  items: HomeItem[];
  tasks: CareTask[];
  settings: Settings;
  debug: DebugEntry[];
}

const KEY = "homecare:v1";
const DEFAULT_SETTINGS: Settings = {
  inference: "AUTO",
  allowPhotosToCloud: false,
  languageCode: "en",
  currency: "USD",
  showDebug: false,
  onboarded: false,
};

function load(): State {
  try {
    const raw = localStorage.getItem(KEY);
    if (raw) {
      const s = JSON.parse(raw) as Partial<State>;
      return { items: s.items ?? [], tasks: s.tasks ?? [], settings: { ...DEFAULT_SETTINGS, ...s.settings }, debug: [] };
    }
  } catch {
    /* storage unavailable: start empty */
  }
  return { items: [], tasks: [], settings: DEFAULT_SETTINGS, debug: [] };
}

let state = load();
const listeners = new Set<() => void>();

function set(next: Partial<State>) {
  state = { ...state, ...next };
  try {
    const { debug: _debug, ...persisted } = state;
    localStorage.setItem(KEY, JSON.stringify(persisted));
  } catch {
    /* ignore */
  }
  listeners.forEach((l) => l());
}

const id = () => crypto.randomUUID();

export function useStore<T>(selector: (s: State) => T): T {
  return useSyncExternalStore(
    (l) => { listeners.add(l); return () => listeners.delete(l); },
    () => selector(state),
  );
}

export const store = {
  get: () => state,
  updateSettings: (patch: Partial<Settings>) => set({ settings: { ...state.settings, ...patch } }),
  log: (e: Omit<DebugEntry, "at">) => set({ debug: [{ ...e, at: Date.now() }, ...state.debug].slice(0, 30) }),

  saveItem: (item: HomeItem) => set({ items: [item, ...state.items.filter((i) => i.id !== item.id)] }),
  deleteItem: (itemId: string) =>
    set({ items: state.items.filter((i) => i.id !== itemId), tasks: state.tasks.filter((t) => t.itemId !== itemId) }),
  saveFromLabel: (r: LabelReading) => store.saveItem({ ...r, id: id(), lastCondition: "unknown" }),
  saveFromDiagnosis: (d: Diagnosis) =>
    store.saveItem({ id: id(), name: d.item, brand: null, model: null, category: d.category, manufactureYear: null, powerInfo: null, lastCondition: d.condition }),

  addTaskFromDiagnosis: (d: Diagnosis) => {
    const verb = { monitor: "Check", clean: "Clean", repair: "Repair", replace: "Replace", call_pro: "Call a pro for" }[d.action];
    const task: CareTask = {
      id: id(), itemId: null, title: `${verb} ${d.item.charAt(0).toLowerCase()}${d.item.slice(1)}`,
      intervalDays: 0, diy: d.diy, why: d.summary, nextDue: TaskScheduler.firstDue(today(), 0, d.urgencyDays),
      lastDone: null, completed: false,
    };
    set({ tasks: [...state.tasks, task] });
  },
  addPlannedTasks: (itemId: string, planned: PlannedTask[], dueOffsets?: number[]) => {
    const t = today();
    const tasks = planned.map((p, i): CareTask => ({
      ...p, id: id(), itemId, lastDone: null, completed: false,
      nextDue: dueOffsets ? addDays(t, dueOffsets[i % dueOffsets.length]) : TaskScheduler.firstDue(t, p.intervalDays),
    }));
    set({ tasks: [...state.tasks, ...tasks] });
  },
  markDone: (taskId: string) =>
    set({ tasks: state.tasks.map((t) => (t.id === taskId ? TaskScheduler.markDone(t, today()) : t)) }),
  snooze: (taskId: string) =>
    set({ tasks: state.tasks.map((t) => (t.id === taskId ? TaskScheduler.snooze(t, today()) : t)) }),
  deleteTask: (taskId: string) => set({ tasks: state.tasks.filter((t) => t.id !== taskId) }),

  /** Seeds the demo home (idempotent by item name) with varied due dates. */
  loadDemoHome: () => {
    const existing = new Set(state.items.map((i) => i.name.toLowerCase()));
    let index = 0;
    for (const [item, tasks] of demoHome(new Date().getFullYear())) {
      if (existing.has(item.name.toLowerCase())) continue;
      const itemId = id();
      store.saveItem({ ...item, id: itemId });
      const offsets = tasks.map(() => DUE_OFFSETS[index++ % DUE_OFFSETS.length]);
      store.addPlannedTasks(itemId, tasks, offsets);
    }
  },
};
