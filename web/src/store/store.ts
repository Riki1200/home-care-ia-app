import { useSyncExternalStore } from "react";
import { DUE_OFFSETS, demoHome } from "../domain/demoHome";
import { SEASON_INFO, type CareTask, type ChecklistItem, type DebugEntry, type Diagnosis, type HomeItem, type LabelReading, type PlannedTask, type Season, type Settings, type TaskEvent, type TaskEventType } from "../domain/models";
import { TaskScheduler, addDays, today } from "../domain/scheduler";

/** Local-first store: inventory, tasks and settings stay in this browser. Draft photos live only in the session store (store/session.ts) until a scan is finished. */
interface State {
  items: HomeItem[];
  tasks: CareTask[];
  /** Task history, newest first. */
  events: TaskEvent[];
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
      return { items: s.items ?? [], tasks: s.tasks ?? [], events: s.events ?? [], settings: { ...DEFAULT_SETTINGS, ...s.settings }, debug: [] };
    }
  } catch {
    /* storage unavailable: start empty */
  }
  return { items: [], tasks: [], events: [], settings: DEFAULT_SETTINGS, debug: [] };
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

const event = (task: CareTask, type: TaskEventType, date: string): TaskEvent =>
  ({ id: id(), taskId: task.id, itemId: task.itemId, type, date, title: task.title });

const sortEvents = (events: TaskEvent[]) => [...events].sort((a, b) => b.date.localeCompare(a.date));

/** Realistic past history for the sample home: scheduled months ago, done on time, one snooze. */
function demoHistory(task: CareTask, t: string): TaskEvent[] {
  const interval = Math.max(30, task.intervalDays);
  const created = addDays(t, -(Math.min(interval * 3, 300) + 10));
  const done = [1, 2, 3].map((k) => addDays(task.nextDue, -interval * k)).filter((d) => d > created && d <= t);
  const out = [event(task, "CREATED", created), ...done.map((d) => event(task, "DONE", d))];
  if (done.length && task.title.length % 2 === 0) {
    const snoozed = addDays(done[0], -5);
    if (snoozed > created) out.push(event(task, "SNOOZED", snoozed));
  }
  return out;
}

function act(taskId: string, type: TaskEventType, change: ((t: CareTask) => CareTask) | null): () => void {
  const previous = state.tasks.find((t) => t.id === taskId);
  if (!previous) return () => {};
  const e = event(previous, type, today());
  set({
    tasks: change ? state.tasks.map((t) => (t.id === taskId ? change(t) : t)) : state.tasks.filter((t) => t.id !== taskId),
    events: [e, ...state.events],
  });
  return () => set({
    tasks: change ? state.tasks.map((t) => (t.id === taskId ? previous : t)) : [...state.tasks, previous],
    events: state.events.filter((x) => x.id !== e.id),
  });
}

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
    set({ tasks: [...state.tasks, task], events: sortEvents([event(task, "CREATED", today()), ...state.events]) });
  },
  /** One-time task from a Season Mode step, due by priority and linked to the item it mentions. */
  addChecklistTask: (step: ChecklistItem, season: Season) => {
    const ref = step.itemRef?.trim().toLowerCase() ?? "";
    const words = (n: string) => n.toLowerCase().split(/[\s()+]+/).filter((w) => w.length > 3);
    const item = !ref ? undefined
      : state.items.find((i) => i.name.toLowerCase() === ref)
        ?? state.items.find((i) => i.name.toLowerCase().includes(ref) || ref.includes(i.name.toLowerCase()))
        ?? state.items.find((i) => words(i.name).some((w) => ref.includes(w)));
    const task: CareTask = {
      id: id(), itemId: item?.id ?? null, title: step.title, intervalDays: 0, diy: true,
      why: `${SEASON_INFO[season].title} preparation`,
      nextDue: TaskScheduler.firstDue(today(), 0, { high: 3, medium: 7, low: 14 }[step.priority]),
      lastDone: null, completed: false,
    };
    set({ tasks: [...state.tasks, task], events: sortEvents([event(task, "CREATED", today()), ...state.events]) });
  },
  addPlannedTasks: (itemId: string, planned: PlannedTask[], dueOffsets?: number[]) => {
    const t = today();
    const tasks = planned.map((p, i): CareTask => ({
      ...p, id: id(), itemId, lastDone: null, completed: false,
      nextDue: dueOffsets ? addDays(t, dueOffsets[i % dueOffsets.length]) : TaskScheduler.firstDue(t, p.intervalDays),
    }));
    const t2 = today();
    const history = dueOffsets ? tasks.flatMap((x) => demoHistory(x, t2)) : tasks.map((x) => event(x, "CREATED", t2));
    set({ tasks: [...state.tasks, ...tasks], events: sortEvents([...history, ...state.events]) });
  },
  /** Each action records a history event and returns an undo function. */
  markDone: (taskId: string) => act(taskId, "DONE", (t) => TaskScheduler.markDone(t, today())),
  snooze: (taskId: string) => act(taskId, "SNOOZED", (t) => TaskScheduler.snooze(t, today())),
  deleteTask: (taskId: string) => act(taskId, "REMOVED", null),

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
