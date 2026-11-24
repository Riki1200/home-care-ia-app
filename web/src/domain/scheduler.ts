import type { CareTask } from "./models";

export type DueStatus = "OVERDUE" | "DUE_TODAY" | "DUE_SOON" | "UPCOMING";
const DUE_SOON_DAYS = 7;
const DAY = 86_400_000;

export function today(): string {
  const d = new Date();
  return toIso(new Date(d.getFullYear(), d.getMonth(), d.getDate()));
}
function toIso(d: Date): string {
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
}
function parse(iso: string): Date {
  const [y, m, d] = iso.split("-").map(Number);
  return new Date(y, m - 1, d);
}
export function addDays(iso: string, days: number): string {
  const d = parse(iso);
  d.setDate(d.getDate() + days);
  return toIso(d);
}
export function daysUntil(from: string, to: string): number {
  return Math.round((parse(to).getTime() - parse(from).getTime()) / DAY);
}

export const TaskScheduler = {
  firstDue: (t: string, intervalDays: number, urgencyDays?: number) =>
    addDays(t, Math.max(0, urgencyDays ?? Math.min(intervalDays, 7))),
  markDone: (task: CareTask, t: string): CareTask =>
    task.intervalDays <= 0
      ? { ...task, lastDone: t, completed: true }
      : { ...task, lastDone: t, nextDue: addDays(t, task.intervalDays) },
  snooze: (task: CareTask, t: string, days = 7): CareTask => ({
    ...task,
    nextDue: addDays(task.nextDue < t ? t : task.nextDue, days),
  }),
  status: (task: CareTask, t: string): DueStatus => {
    const d = daysUntil(t, task.nextDue);
    return d < 0 ? "OVERDUE" : d === 0 ? "DUE_TODAY" : d <= DUE_SOON_DAYS ? "DUE_SOON" : "UPCOMING";
  },
  dueLabel: (task: CareTask, t: string) => {
    const d = daysUntil(t, task.nextDue);
    if (d < -1) return `Overdue by ${-d} days`;
    if (d === -1) return "Overdue by 1 day";
    if (d === 0) return "Due today";
    if (d === 1) return "Due tomorrow";
    return `Due in ${d} days`;
  },
  intervalLabel: (n: number) => {
    if (n <= 0) return "One-time";
    if (n === 1) return "Daily";
    if (n === 7) return "Weekly";
    if (n % 365 === 0) return n === 365 ? "Yearly" : `Every ${n / 365} years`;
    if (n % 30 === 0) return n === 30 ? "Monthly" : `Every ${n / 30} months`;
    return `Every ${n} days`;
  },
};
