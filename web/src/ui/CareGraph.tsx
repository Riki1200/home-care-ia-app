import { useEffect, useMemo, useState } from "react";
import type { CareTask, HomeItem } from "../domain/models";
import { TaskScheduler, type DueStatus } from "../domain/scheduler";

export type GraphSelection = { kind: "item"; id: string } | { kind: "task"; id: string } | null;

export const STATUS_COLOR: Record<DueStatus, string> = {
  OVERDUE: "var(--color-critical)",
  DUE_TODAY: "var(--color-warning)",
  DUE_SOON: "var(--color-caution)",
  UPCOMING: "var(--color-positive)",
};

interface Node {
  key: string;
  sel: GraphSelection;
  x: number;
  y: number;
  r: number;
  color: string;
  label?: string;
  pulse?: boolean;
  group: string;
  parent?: { x: number; y: number };
}

const SIZE = 600;
const ORPHAN = "__orphan__";

function layout(items: HomeItem[], tasks: CareTask[], today: string): Node[] {
  const c = SIZE / 2;
  const byItem = new Map<string, CareTask[]>();
  for (const t of tasks) {
    const k = t.itemId && items.some((i) => i.id === t.itemId) ? t.itemId : ORPHAN;
    byItem.set(k, [...(byItem.get(k) ?? []), t]);
  }
  const groups: Array<[string, string]> = [...items.map((i): [string, string] => [i.id, i.name]), ...(byItem.has(ORPHAN) ? [[ORPHAN, "Scan results"] as [string, string]] : [])];
  const nodes: Node[] = [{ key: "home", sel: null, x: c, y: c, r: 30, color: "var(--color-primary)", group: "home" }];
  const sector = (2 * Math.PI) / Math.max(1, groups.length);
  groups.forEach(([id, name], i) => {
    const a = -Math.PI / 2 + i * sector;
    const ip = { x: c + Math.cos(a) * SIZE * 0.25, y: c + Math.sin(a) * SIZE * 0.25 };
    nodes.push({ key: `i-${id}`, sel: id === ORPHAN ? null : { kind: "item", id }, ...ip, r: 16, color: "var(--color-primary)", label: name, group: id, parent: { x: c, y: c } });
    const list = byItem.get(id) ?? [];
    const step = Math.min((sector * 0.8) / Math.max(1, list.length), 0.42);
    list.forEach((t, j) => {
      const ta = a + (j - (list.length - 1) / 2) * step;
      const status = TaskScheduler.status(t, today);
      nodes.push({
        key: `t-${t.id}`, sel: { kind: "task", id: t.id },
        x: c + Math.cos(ta) * SIZE * 0.42, y: c + Math.sin(ta) * SIZE * 0.42, r: 10,
        color: STATUS_COLOR[status], pulse: status === "OVERDUE", group: id, parent: ip,
      });
    });
  });
  return nodes;
}

const same = (a: GraphSelection, b: GraphSelection) => !!a && !!b && a.kind === b.kind && a.id === b.id;

/** Care graph: home in the center, items on an inner ring, tasks on an outer ring. */
export function CareGraph({ items, tasks, today, selection, onSelect }: {
  items: HomeItem[]; tasks: CareTask[]; today: string; selection: GraphSelection; onSelect: (s: GraphSelection) => void;
}) {
  const nodes = useMemo(() => layout(items, tasks, today), [items, tasks, today]);
  const [shown, setShown] = useState(false);
  useEffect(() => { const t = requestAnimationFrame(() => setShown(true)); return () => cancelAnimationFrame(t); }, []);

  const activeGroup = selection?.kind === "item" ? selection.id
    : selection?.kind === "task" ? (nodes.find((n) => same(n.sel, selection))?.group ?? null) : null;
  const dim = (n: Node) => activeGroup !== null && n.group !== activeGroup && n.group !== "home";
  const c = SIZE / 2;
  const place = (n: { x: number; y: number }) => (shown ? n : { x: c, y: c });

  return (
    <div className="overflow-hidden rounded-2xl border border-line bg-card">
      <svg viewBox={`0 0 ${SIZE} ${SIZE}`} className="block w-full" role="img"
        aria-label={`Care graph: ${items.length} items and ${tasks.length} tasks. Select a node for details.`}
        onClick={(e) => { if (e.target === e.currentTarget) onSelect(null); }}>
        <g>
          {nodes.filter((n) => n.parent).map((n) => {
            const p = place(n.parent!), q = place(n);
            const hi = activeGroup !== null && n.group === activeGroup;
            return <line key={`e-${n.key}`} x1={p.x} y1={p.y} x2={q.x} y2={q.y}
              stroke={hi ? "var(--color-primary)" : "var(--color-line)"} strokeWidth={hi ? 3 : 1.8} strokeLinecap="round"
              opacity={dim(n) ? 0.35 : 1} style={{ transition: "all .7s cubic-bezier(.2,.8,.2,1)" }} />;
          })}
        </g>
        {nodes.map((n) => {
          const p = place(n);
          const selected = same(n.sel, selection);
          const style = { transition: "all .7s cubic-bezier(.2,.8,.2,1)", cursor: n.sel ? "pointer" : "default" } as const;
          return (
            <g key={n.key} opacity={dim(n) ? 0.3 : 1} style={style}
              onClick={(e) => { e.stopPropagation(); if (n.sel) onSelect(selected ? null : n.sel); }}
              tabIndex={n.sel ? 0 : -1} role={n.sel ? "button" : undefined}
              aria-label={n.label ?? (n.sel?.kind === "task" ? tasks.find((t) => t.id === n.sel!.id)?.title : "Home")}
              onKeyDown={(e) => { if (n.sel && (e.key === "Enter" || e.key === " ")) { e.preventDefault(); onSelect(selected ? null : n.sel); } }}>
              {n.pulse && (
                <circle cx={p.x} cy={p.y} r={n.r} fill={n.color} opacity={0.35}>
                  <animate attributeName="r" values={`${n.r};${n.r * 2.3}`} dur="1.4s" repeatCount="indefinite" />
                  <animate attributeName="opacity" values="0.35;0" dur="1.4s" repeatCount="indefinite" />
                </circle>
              )}
              {n.sel?.kind === "item"
                ? <circle cx={p.x} cy={p.y} r={n.r} fill="var(--color-card)" stroke="var(--color-primary)" strokeWidth={2.5} />
                : <circle cx={p.x} cy={p.y} r={n.r} fill={n.color} />}
              {selected && <circle cx={p.x} cy={p.y} r={n.r + 6} fill="none" stroke="var(--color-primary)" strokeWidth={2.5} />}
              {n.group === "home" && <text x={p.x} y={p.y + 5} textAnchor="middle" fontSize="14" fontWeight="700" fill="#fff">Home</text>}
              {n.label && (
                <g>
                  <rect x={p.x - n.label.length * 3.6 - 6} y={p.y + n.r + 4} width={n.label.length * 7.2 + 12} height={20} rx={6} fill="var(--color-card)" opacity={0.92} />
                  <text x={p.x} y={p.y + n.r + 18} textAnchor="middle" fontSize="12" fontWeight="600" fill="var(--color-ink)">{n.label}</text>
                </g>
              )}
            </g>
          );
        })}
      </svg>
    </div>
  );
}
