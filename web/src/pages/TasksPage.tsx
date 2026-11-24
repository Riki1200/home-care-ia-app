import { TaskScheduler, today, type DueStatus } from "../domain/scheduler";
import { store, useStore } from "../store/store";
import { Button, Card, PageTitle } from "../ui/components";

const COLOR: Record<DueStatus, string> = { OVERDUE: "#B3261E", DUE_TODAY: "#C75000", DUE_SOON: "#8D6E00", UPCOMING: "#1F6F5C" };

export function TasksPage() {
  const tasks = useStore((s) => s.tasks);
  const items = useStore((s) => s.items);
  const t = today();
  const names = new Map(items.map((i) => [i.id, i.name]));
  const open = tasks.filter((x) => !x.completed).sort((a, b) => a.nextDue.localeCompare(b.nextDue));
  return (
    <div className="space-y-4">
      <PageTitle>Tasks</PageTitle>
      {open.length === 0 && (
        <Card className="space-y-3 text-center">
          <p className="text-4xl">✅</p>
          <p className="text-lg font-semibold">No tasks yet</p>
          <p>Scan something or generate a maintenance plan from My Home.</p>
          <Button variant="accent" onClick={() => store.loadDemoHome()}>Load demo home</Button>
        </Card>
      )}
      <div className="grid gap-3 md:grid-cols-2">
        {open.map((task) => {
          const status = TaskScheduler.status(task, t);
          return (
            <Card key={task.id} className="space-y-1">
              <p className="font-semibold" style={{ color: COLOR[status] }}>{TaskScheduler.dueLabel(task, t)}</p>
              <h2 className="text-lg font-semibold">{task.title}</h2>
              <p className="text-sm text-ink/70">
                {[task.itemId ? names.get(task.itemId) : null, TaskScheduler.intervalLabel(task.intervalDays), task.diy ? "DIY" : "Pro"].filter(Boolean).join(" · ")}
              </p>
              {task.why && <p>{task.why}</p>}
              <div className="flex flex-wrap gap-1 pt-1">
                <Button onClick={() => store.markDone(task.id)}>Done</Button>
                <Button variant="text" onClick={() => store.snooze(task.id)}>Snooze 7 days</Button>
                <Button variant="text" onClick={() => store.deleteTask(task.id)}>Delete</Button>
              </div>
            </Card>
          );
        })}
      </div>
    </div>
  );
}
