import { useEffect, useRef, useState } from "react";
import type { CareTask } from "../domain/models";
import { TaskScheduler, daysUntil, today, type DueStatus } from "../domain/scheduler";
import { store, useStore } from "../store/store";
import { CareGraph, STATUS_COLOR, type GraphSelection } from "../ui/CareGraph";
import { HistoryTimeline } from "../ui/HistoryTimeline";
import { Button, Chip, EmptyState, PageTitle, Section, type Tone } from "../ui/components";

const TONE: Record<DueStatus, Tone> = { OVERDUE: "critical", DUE_TODAY: "warning", DUE_SOON: "caution", UPCOMING: "neutral" };

export function TasksPage() {
  const tasks = useStore((s) => s.tasks);
  const items = useStore((s) => s.items);
  const events = useStore((s) => s.events);
  const [view, setView] = useState<"graph" | "list">("graph");
  const [selection, setSelection] = useState<GraphSelection>(null);
  const [undo, setUndo] = useState<{ message: string; run: () => void } | null>(null);
  const undoTimer = useRef<number | undefined>(undefined);

  const t = today();
  const names = new Map(items.map((i) => [i.id, i.name]));
  const open = tasks.filter((x) => !x.completed).sort((a, b) => a.nextDue.localeCompare(b.nextDue));
  const overdue = open.filter((x) => TaskScheduler.status(x, t) === "OVERDUE").length;
  const thisWeek = open.filter((x) => ["DUE_TODAY", "DUE_SOON"].includes(TaskScheduler.status(x, t))).length;
  const onTrack = open.length ? 1 - overdue / open.length : 1;
  const doneThisMonth = events.filter((e) => e.type === "DONE" && daysUntil(e.date, t) <= 30).length;

  const withUndo = (message: string, action: () => () => void) => {
    const revert = action();
    window.clearTimeout(undoTimer.current);
    setUndo({ message, run: revert });
    undoTimer.current = window.setTimeout(() => setUndo(null), 5000);
  };
  useEffect(() => () => window.clearTimeout(undoTimer.current), []);

  const actions = (task: CareTask) => ({
    done: () => withUndo("Marked done", () => store.markDone(task.id)),
    snooze: () => withUndo("Snoozed for 7 days", () => store.snooze(task.id)),
    remove: () => { withUndo("Task removed", () => store.deleteTask(task.id)); setSelection(null); },
  });

  const groups = ([
    ["Overdue", open.filter((x) => TaskScheduler.status(x, t) === "OVERDUE")],
    ["This week", open.filter((x) => ["DUE_TODAY", "DUE_SOON"].includes(TaskScheduler.status(x, t)))],
    ["Later", open.filter((x) => TaskScheduler.status(x, t) === "UPCOMING")],
  ] as Array<[string, CareTask[]]>).filter(([, list]) => list.length > 0);

  const scoreColor = overdue === 0 ? "var(--color-positive)" : onTrack >= 0.7 ? "var(--color-caution)" : "var(--color-critical)";

  return (
    <div className="space-y-6">
      <PageTitle subtitle="Recurring care for everything in your home.">Tasks</PageTitle>
      {open.length === 0 && (
        <EmptyState title="Nothing scheduled" body="Tasks appear here when you add a scan result or generate a maintenance plan for an item.">
          <Button onClick={() => store.loadDemoHome()}>Load sample home</Button>
        </EmptyState>
      )}

      {open.length > 0 && (
        <>
          <section className="space-y-3 rounded-2xl border border-line bg-card p-5">
            <div className="flex items-end gap-3">
              <span className="text-5xl font-extrabold tracking-tight" style={{ color: scoreColor }}>{Math.round(onTrack * 100)}%</span>
              <span className="pb-2 text-muted">of tasks on track</span>
            </div>
            <div className="h-1.5 overflow-hidden rounded-full" style={{ background: `color-mix(in srgb, ${scoreColor} 12%, transparent)` }}>
              <div className="h-full rounded-full transition-[width] duration-700" style={{ width: `${onTrack * 100}%`, background: scoreColor }} />
            </div>
            <div className="flex flex-wrap gap-2">
              <Chip tone={overdue ? "critical" : "neutral"}>{overdue} overdue</Chip>
              <Chip tone="caution">{thisWeek} this week</Chip>
              <Chip>{open.length} open</Chip>
              <Chip tone="positive">{doneThisMonth} done this month</Chip>
            </div>
          </section>

          <div className="flex rounded-xl bg-[color-mix(in_srgb,var(--color-line)_45%,transparent)] p-1" role="tablist">
            {(["graph", "list"] as const).map((v) => (
              <button key={v} role="tab" aria-selected={view === v} onClick={() => setView(v)}
                className={`h-9 flex-1 rounded-lg text-sm font-semibold transition ${view === v ? "bg-card text-ink shadow-sm" : "text-muted hover:text-ink"}`}>
                {v === "graph" ? "Care graph" : "List"}
              </button>
            ))}
          </div>
        </>
      )}

      {open.length > 0 && view === "graph" && (
        <div className="space-y-4">
          <CareGraph items={items} tasks={open} today={t} selection={selection} onSelect={setSelection} />
          <div className="flex flex-wrap gap-4 px-1 text-sm text-muted">
            {([["OVERDUE", "Overdue"], ["DUE_SOON", "This week"], ["UPCOMING", "On track"]] as Array<[DueStatus, string]>).map(([s, l]) => (
              <span key={s} className="inline-flex items-center gap-2"><span className="h-2 w-2 rounded-full" style={{ background: STATUS_COLOR[s] }} />{l}</span>
            ))}
          </div>
          <div key={selection ? `${selection.kind}-${selection.id}` : "none"} className="animate-rise">
            {selection === null && (
              <>
                <p className="mb-3 px-1 text-sm text-muted">Select a node to see its history.</p>
                <Section title="Recent activity">
                  <div className="p-5"><HistoryTimeline events={events.slice(0, 8)} today={t} showTitle /></div>
                </Section>
              </>
            )}
            {selection?.kind === "item" && (
              <Section title={names.get(selection.id) ?? "Item"}>
                {open.filter((x) => x.itemId === selection.id).map((task) => {
                  const s = TaskScheduler.status(task, t);
                  return (
                    <button key={task.id} onClick={() => setSelection({ kind: "task", id: task.id })}
                      className="flex w-full items-center gap-3 px-5 py-3 text-left hover:bg-primary/5">
                      <span className="h-2.5 w-2.5 rounded-full" style={{ background: STATUS_COLOR[s] }} />
                      <span className="flex-1"><span className="block font-semibold">{task.title}</span>
                        <span className="text-sm text-muted">{TaskScheduler.intervalLabel(task.intervalDays)}</span></span>
                      <Chip tone={TONE[s]}>{TaskScheduler.dueLabel(task, t)}</Chip>
                    </button>
                  );
                })}
                <div className="p-5">
                  <p className="mb-3 text-[11px] font-semibold tracking-[0.08em] text-muted uppercase">History</p>
                  <HistoryTimeline events={events.filter((e) => e.itemId === selection.id).slice(0, 6)} today={t} showTitle />
                </div>
              </Section>
            )}
            {selection?.kind === "task" && (() => {
              const task = open.find((x) => x.id === selection.id);
              if (!task) return null;
              const s = TaskScheduler.status(task, t);
              const a = actions(task);
              return (
                <Section title={(task.itemId && names.get(task.itemId)) || "Task"}>
                  <div className="space-y-3 p-5">
                    <div className="flex items-start gap-3">
                      <h3 className="flex-1 text-lg font-semibold">{task.title}</h3>
                      <Chip tone={TONE[s]}>{TaskScheduler.dueLabel(task, t)}</Chip>
                    </div>
                    <p className="text-sm text-muted">{TaskScheduler.intervalLabel(task.intervalDays)} · {task.diy ? "DIY" : "Professional"}</p>
                    {task.why && <p>{task.why}</p>}
                    <div className="grid grid-cols-2 gap-3">
                      <Button onClick={a.done}>Mark done</Button>
                      <Button variant="secondary" onClick={a.snooze}>Snooze</Button>
                    </div>
                  </div>
                  <div className="p-5">
                    <p className="mb-3 text-[11px] font-semibold tracking-[0.08em] text-muted uppercase">History</p>
                    <HistoryTimeline events={events.filter((e) => e.taskId === task.id)} today={t} showTitle={false} />
                  </div>
                  <div className="flex justify-end px-2 py-1"><Button variant="danger" onClick={a.remove}>Remove task</Button></div>
                </Section>
              );
            })()}
          </div>
        </div>
      )}

      {view === "list" && groups.map(([title, list]) => (
        <Section key={title} title={`${title}  ${list.length}`}>
          {list.map((task) => {
            const a = actions(task);
            return (
              <div key={task.id} className="animate-rise px-5 pt-4 pb-2">
                <div className="flex items-start gap-3">
                  <div className="flex-1">
                    <p className="font-semibold">{task.title}</p>
                    <p className="text-sm text-muted">
                      {[task.itemId ? names.get(task.itemId) : null, TaskScheduler.intervalLabel(task.intervalDays), task.diy ? "DIY" : "Professional"].filter(Boolean).join(" · ")}
                    </p>
                    {task.why && <p className="mt-1">{task.why}</p>}
                  </div>
                  <Chip tone={TONE[TaskScheduler.status(task, t)]}>{TaskScheduler.dueLabel(task, t)}</Chip>
                </div>
                <div className="flex">
                  <Button variant="quiet" onClick={a.done}>Mark done</Button>
                  <Button variant="danger" onClick={a.snooze}>Snooze 7 days</Button>
                  <span className="flex-1" />
                  <Button variant="danger" onClick={a.remove}>Remove</Button>
                </div>
              </div>
            );
          })}
        </Section>
      ))}

      {undo && (
        <div role="status" className="animate-rise fixed inset-x-4 bottom-24 z-40 mx-auto flex max-w-md items-center gap-3 rounded-xl bg-ink px-4 py-2 text-white shadow-xl md:bottom-8">
          <span className="flex-1 text-sm">{undo.message}</span>
          <button className="h-9 rounded-lg px-3 text-sm font-semibold text-[#8FD3BF]" onClick={() => { undo.run(); setUndo(null); }}>Undo</button>
        </div>
      )}
    </div>
  );
}
