import { useEffect, useState, type ReactNode } from "react";
import type { AiSource, OnDeviceStatus } from "../ai/types";
import type { CareAction, Category, Diagnosis, PrivacyVerdict, Severity } from "../domain/models";
import { engine } from "../services";
import { useStore } from "../store/store";

export const PRIVACY_PROMISE =
  "Photos of your home never leave your device. Only anonymous text descriptions go to the cloud, and only if you allow it.";

export type Tone = "brand" | "positive" | "caution" | "warning" | "critical" | "neutral" | "cloud";
const TONE: Record<Tone, string> = {
  brand: "var(--color-primary)",
  positive: "var(--color-positive)",
  caution: "var(--color-caution)",
  warning: "var(--color-warning)",
  critical: "var(--color-critical)",
  neutral: "var(--color-muted)",
  cloud: "var(--color-cloud)",
};

export function PageTitle({ children, action, subtitle }: { children: ReactNode; action?: ReactNode; subtitle?: string }) {
  return (
    <header className="mb-8">
      <div className="flex items-end justify-between gap-3">
        <h1 className="text-3xl font-extrabold tracking-tight text-ink">{children}</h1>
        {action}
      </div>
      {subtitle && <p className="mt-2 text-lg text-muted">{subtitle}</p>}
    </header>
  );
}

/** Grouped container with an uppercase header, iOS-style. */
export function Section({ title, footer, children, className = "" }: { title?: string; footer?: ReactNode; children: ReactNode; className?: string }) {
  return (
    <section className={className}>
      {title && <h2 className="mb-2 px-1 text-xs font-semibold tracking-[0.08em] text-muted uppercase">{title}</h2>}
      <div className="divide-y divide-line overflow-hidden rounded-2xl border border-line bg-card">{children}</div>
      {footer && <p className="mt-2 px-1 text-sm text-muted">{footer}</p>}
    </section>
  );
}

export function Chip({ children, tone = "neutral" }: { children: ReactNode; tone?: Tone }) {
  const color = TONE[tone];
  return (
    <span className="inline-flex items-center rounded-md px-2 py-1 text-xs font-semibold whitespace-nowrap"
      style={{ color, background: `color-mix(in srgb, ${color} 10%, transparent)` }}>
      {children}
    </span>
  );
}

export function SourceLabel({ source }: { source: AiSource }) {
  const tone: Tone = source === "ON_DEVICE" ? "brand" : "cloud";
  const color = TONE[tone];
  return (
    <span className="inline-flex items-center gap-1.5 rounded-md px-2 py-1 text-xs font-semibold whitespace-nowrap"
      style={{ color, background: `color-mix(in srgb, ${color} 10%, transparent)` }}
      aria-label={source === "ON_DEVICE" ? "Answered on this device" : "Answered by the cloud model"}>
      <span className="h-1.5 w-1.5 rounded-full" style={{ background: color }} />
      {source === "ON_DEVICE" ? "On-device" : "Cloud"}
    </span>
  );
}

export function Button({ children, onClick, disabled, variant = "primary", className = "" }: {
  children: ReactNode; onClick?: () => void; disabled?: boolean; variant?: "primary" | "secondary" | "quiet" | "danger"; className?: string;
}) {
  const styles = {
    primary: "h-13 bg-primary px-6 text-white hover:bg-primary/90",
    secondary: "h-12 border border-line bg-card px-5 text-primary hover:bg-primary/5",
    quiet: "h-10 px-3 text-primary hover:bg-primary/5",
    danger: "h-10 px-3 text-muted hover:text-critical",
  }[variant];
  return (
    <button onClick={onClick} disabled={disabled}
      className={`inline-flex items-center justify-center rounded-xl text-sm font-semibold transition focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary disabled:cursor-not-allowed disabled:opacity-40 ${styles} ${className}`}>
      {children}
    </button>
  );
}

/** Inline message with an accent bar. */
export function Banner({ title, children, tone = "neutral", onDismiss }: { title?: string; children: ReactNode; tone?: Tone; onDismiss?: () => void }) {
  const color = TONE[tone];
  return (
    <div role="status" className="flex gap-3 rounded-xl py-3 pr-3" style={{ background: `color-mix(in srgb, ${color} 7%, transparent)` }}>
      <span className="w-[3px] shrink-0 rounded-full" style={{ background: color }} />
      <div className="flex-1">
        {title && <p className="text-sm font-semibold" style={{ color }}>{title}</p>}
        <div className="text-sm">{children}</div>
      </div>
      {onDismiss && <button className="self-start text-sm font-semibold text-primary" onClick={onDismiss}>Dismiss</button>}
    </div>
  );
}

export function EmptyState({ title, body, children }: { title: string; body: string; children: ReactNode }) {
  return (
    <Section>
      <div className="space-y-2 p-8 text-center">
        <p className="text-lg font-semibold">{title}</p>
        <p className="text-muted">{body}</p>
        <div className="flex flex-wrap justify-center gap-3 pt-3">{children}</div>
      </div>
    </Section>
  );
}

const ACTION_LABEL: Record<CareAction, string> = { monitor: "Monitor", clean: "Clean", repair: "Repair", replace: "Replace", call_pro: "Call a professional" };
const SEVERITY_TONE: Record<Severity, Tone> = { low: "positive", medium: "caution", high: "warning", urgent: "critical" };
export const categoryLabel = (c: Category) => (c === "hvac" ? "HVAC" : c.charAt(0).toUpperCase() + c.slice(1));

export function urgencyLabel(days: number) {
  if (days <= 0) return "Today";
  if (days === 1) return "Within 1 day";
  return days < 60 ? `Within ${days} days` : `Within ${Math.round(days / 30)} months`;
}

export function DiagnosisCard({ d, source, latencyMs }: { d: Diagnosis; source: AiSource; latencyMs: number }) {
  return (
    <Section title="Diagnosis" footer={`${categoryLabel(d.category)} · condition ${d.condition} · ${latencyMs} ms`}>
      <div className="space-y-4 p-5">
        <div className="flex items-center gap-3">
          <h3 className="flex-1 text-lg font-semibold">{d.item}</h3>
          <SourceLabel source={source} />
        </div>
        <div>
          <p className="text-[11px] font-semibold tracking-[0.08em] text-muted uppercase">Recommended action</p>
          <p className={`text-3xl font-extrabold tracking-tight ${d.action === "call_pro" ? "text-critical" : "text-primary"}`}>{ACTION_LABEL[d.action]}</p>
        </div>
        <div className="flex flex-wrap gap-2">
          <Chip tone={SEVERITY_TONE[d.severity]}>{d.severity.charAt(0).toUpperCase() + d.severity.slice(1)} severity</Chip>
          <Chip>{urgencyLabel(d.urgencyDays)}</Chip>
          <Chip>{d.diy ? "DIY" : "Professional"}</Chip>
        </div>
        {d.summary && <p className="text-base">{d.summary}</p>}
      </div>
      {d.steps.length > 0 && (
        <div className="space-y-3 p-5">
          <p className="text-[11px] font-semibold tracking-[0.08em] text-muted uppercase">{d.diy ? "Steps" : "What to do"}</p>
          <ol className="space-y-2">
            {d.steps.map((s, i) => (
              <li key={i} className="flex gap-3">
                <span className="flex h-6 w-6 shrink-0 items-center justify-center rounded-full bg-primary-soft text-xs font-bold text-primary">{i + 1}</span>
                <span>{s}</span>
              </li>
            ))}
          </ol>
        </div>
      )}
      {d.safetyNote && <div className="p-4"><Banner title="Safety" tone="critical">{d.safetyNote}</Banner></div>}
    </Section>
  );
}

const REASON_LABEL: Record<string, string> = { address: "address", person: "people", id_number: "ID numbers", valuables: "valuables", security: "security", health: "health", other: "personal information" };

/** Explicit consent before any text goes to the cloud, showing the Privacy Router verdict. */
export function ConsentDialog({ verdict, onSend, onKeep }: { verdict: PrivacyVerdict; onSend: (text: string) => void; onKeep: () => void }) {
  const [message, text, label] =
    verdict.kind === "safe"
      ? ["The on-device privacy check passed. Only this text will be sent, never photos:", verdict.text, "Send"]
      : verdict.kind === "sensitive"
        ? [`Sensitive details were found (${verdict.reasons.map((r) => REASON_LABEL[r]).join(", ")}). You can send this redacted version instead:`, verdict.sanitizedText, "Send redacted"]
        : ["The on-device privacy check isn't available, so this text is treated as sensitive. Only this text would be sent, never photos:", verdict.text, "Send anyway"];
  return <Modal title="Use the cloud?" onClose={onKeep}>
    <p>{message}</p>
    <blockquote className="rounded-xl border border-line bg-surface p-3 italic">{text}</blockquote>
    <div className="flex justify-end gap-2">
      <Button variant="quiet" onClick={onKeep}>Keep on device</Button>
      <Button onClick={() => onSend(text)}>{label}</Button>
    </div>
  </Modal>;
}

export function Modal({ title, badge, children, onClose }: { title: string; badge?: ReactNode; children: ReactNode; onClose?: () => void }) {
  return (
    <div className="fixed inset-0 z-50 flex items-end justify-center bg-black/30 p-4 backdrop-blur-[2px] sm:items-center" role="dialog" aria-modal="true" aria-label={title}
      onClick={(e) => { if (e.target === e.currentTarget) onClose?.(); }}>
      <div className="max-h-[90vh] w-full max-w-md space-y-4 overflow-y-auto rounded-2xl border border-line bg-card p-6 shadow-2xl">
        <div className="flex items-center gap-3"><h2 className="flex-1 text-xl font-bold tracking-tight">{title}</h2>{badge}</div>
        {children}
      </div>
    </div>
  );
}

export const KEPT_ON_DEVICE = "Kept on device. Nothing was sent to the cloud.";

/** On-device model status (Chrome Prompt API) with the download button and progress. */
export function ModelStatus() {
  const [status, setStatus] = useState<OnDeviceStatus | null>(null);
  const [progress, setProgress] = useState<number | null>(null);
  const [error, setError] = useState<string | null>(null);
  const refresh = () => engine.onDeviceStatus().then(setStatus);
  useEffect(() => { refresh(); }, []);

  const download = async () => {
    setError(null);
    setProgress(0);
    try {
      await engine.downloadOnDeviceModel((p) => setProgress(p));
    } catch (e) {
      setError(e instanceof Error ? e.message : "Download failed");
    }
    setProgress(null);
    refresh();
  };

  const [chip, tone, body]: [string, Tone, string] =
    status === null ? ["Checking", "neutral", "Checking whether Gemini Nano is available in this browser."]
      : status === "AVAILABLE" ? ["Ready", "positive", "Gemini Nano runs in this browser. Scans stay private and work offline."]
        : status === "UNAVAILABLE" ? ["Unavailable", "neutral", "This browser can't run the on-device model. Photos still never leave the device; text descriptions can use the cloud model with your permission."]
          : ["Not downloaded", "caution", "Download Gemini Nano to analyze photos privately in this browser. It can take a few minutes."];

  return (
    <Section title="On-device AI">
      <div className="space-y-3 p-5">
        <div className="flex items-center gap-3"><p className="flex-1 font-semibold">Private model</p><Chip tone={tone}>{chip}</Chip></div>
        <p className="text-muted">{body}</p>
        {(status === "DOWNLOADABLE" || status === "DOWNLOADING") && (progress === null
          ? <Button variant="secondary" onClick={download}>Download model</Button>
          : <progress className="h-2 w-full accent-primary" value={progress} max={1} aria-label="Model download progress" />)}
        {status === "UNAVAILABLE" && (
          <details className="text-sm">
            <summary className="cursor-pointer font-semibold text-primary">Enable Gemini Nano in Chrome</summary>
            <ol className="mt-2 list-decimal space-y-1 pl-5 text-muted">
              <li>Use desktop Chrome 139 or newer.</li>
              <li>Open <code className="text-ink">chrome://flags/#prompt-api-for-gemini-nano-multimodal-input</code> and set it to Enabled.</li>
              <li>Restart Chrome and reload Home Care.</li>
            </ol>
          </details>
        )}
        {error && <p className="text-sm text-critical">{error}</p>}
      </div>
    </Section>
  );
}

export function DebugPanel() {
  const entries = useStore((s) => s.debug);
  return (
    <div className="rounded-2xl bg-ink p-4 font-mono text-sm text-white">
      <p className="mb-1 font-sans text-[11px] font-semibold tracking-[0.08em] text-white/60 uppercase">AI calls</p>
      {entries.length === 0 && <p className="text-white/60">No AI calls yet.</p>}
      {entries.map((e) => (
        <p key={e.at + e.feature}>{e.feature.padEnd(8)} {(e.source ?? "-").padEnd(9)} {String(e.latencyMs).padStart(6)} ms  {e.outcome}</p>
      ))}
    </div>
  );
}

export function useOnline() {
  const [online, setOnline] = useState(navigator.onLine);
  useEffect(() => {
    const on = () => setOnline(true), off = () => setOnline(false);
    addEventListener("online", on); addEventListener("offline", off);
    return () => { removeEventListener("online", on); removeEventListener("offline", off); };
  }, []);
  return online;
}
