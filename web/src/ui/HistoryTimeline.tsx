import type { TaskEvent, TaskEventType } from "../domain/models";
import { daysUntil } from "../domain/scheduler";

const LABEL: Record<TaskEventType, string> = { CREATED: "Scheduled", DONE: "Completed", SNOOZED: "Snoozed", REMOVED: "Removed" };
const COLOR: Record<TaskEventType, string> = {
  CREATED: "var(--color-primary)", DONE: "var(--color-positive)", SNOOZED: "var(--color-caution)", REMOVED: "var(--color-muted)",
};
const MONTHS = ["Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"];

export function formatDate(iso: string) {
  const [y, m, d] = iso.split("-").map(Number);
  return `${MONTHS[m - 1]} ${d}, ${y}`;
}
function relative(today: string, iso: string) {
  const days = daysUntil(iso, today);
  if (days <= 0) return "today";
  if (days === 1) return "yesterday";
  if (days < 30) return `${days} days ago`;
  if (days < 60) return "1 month ago";
  if (days < 365) return `${Math.floor(days / 30)} months ago`;
  return days < 730 ? "1 year ago" : `${Math.floor(days / 365)} years ago`;
}

/** Vertical timeline of connected dots, newest first. */
export function HistoryTimeline({ events, today, showTitle }: { events: TaskEvent[]; today: string; showTitle: boolean }) {
  return (
    <ol className="relative">
      {events.map((e, i) => (
        <li key={e.id} className="animate-rise relative flex gap-3 pb-4" style={{ animationDelay: `${i * 30}ms` }}>
          {i < events.length - 1 && <span className="absolute top-4 left-[4px] h-full w-[2px] bg-line" aria-hidden />}
          <span className="relative mt-1.5 h-[10px] w-[10px] shrink-0 rounded-full" style={{ background: COLOR[e.type] }} aria-hidden />
          <div>
            <p className="font-semibold">{showTitle ? `${LABEL[e.type]} · ${e.title}` : LABEL[e.type]}</p>
            <p className="text-sm text-muted">{formatDate(e.date)} · {relative(today, e.date)}</p>
          </div>
        </li>
      ))}
    </ol>
  );
}
