import type { CareTask } from "../domain/models";
import { TaskScheduler, today, type DueStatus } from "../domain/scheduler";
import { store, useStore } from "../store/store";
import { Button, Chip, EmptyState, PageTitle, Section, type Tone } from "../ui/components";

const TONE: Record<DueStatus, Tone> = { OVERDUE: "critical", DUE_TODAY: "warning", DUE_SOON: "caution", UPCOMING: "neutral" };

export function TasksPage() {
  const tasks = useStore((s) => s.tasks);
  const items = useStore((s) => s.items);
  const t = today();
  const names = new Map(items.map((i) => [i.id, i.name]));
  const open = tasks.filter((x) => !x.completed).sort((a, b) => a.nextDue.localeCompare(b.nextDue));
  const groups: Array<[string, CareTask[]]> = (
    [
      ["Overdue", open.filter((x) => TaskScheduler.status(x, t) === "OVERDUE")],
      ["This week", open.filter((x) => ["DUE_TODAY", "DUE_SOON"].includes(TaskScheduler.status(x, t)))],
      ["Later", open.filter((x) => TaskScheduler.status(x, t) === "UPCOMING")],
    ] as Array<[string, CareTask[]]>
  ).filter(([, list]) => list.length > 0);

  return (
    <div className="space-y-8">
      <PageTitle subtitle="Recurring care for everything in your home.">Tasks</PageTitle>
      {open.length === 0 && (
        <EmptyState title="Nothing scheduled" body="Tasks appear here when you add a scan result or generate a maintenance plan for an item.">
          <Button onClick={() => store.loadDemoHome()}>Load sample home</Button>
        </EmptyState>
      )}
      {groups.map(([title, list]) => (
        <Section key={title} title={`${title}  ${list.length}`}>
          {list.map((task) => (
            <div key={task.id} className="px-5 pt-4 pb-2">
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
                <Button variant="quiet" onClick={() => store.markDone(task.id)}>Mark done</Button>
                <Button variant="danger" onClick={() => store.snooze(task.id)}>Snooze 7 days</Button>
                <span className="flex-1" />
                <Button variant="danger" onClick={() => store.deleteTask(task.id)}>Remove</Button>
              </div>
            </div>
          ))}
        </Section>
      ))}
    </div>
  );
}
