import { useEffect, useState, type ReactNode } from "react";
import type { AiSource, OnDeviceStatus } from "../ai/types";
import type { CareAction, Diagnosis, PrivacyVerdict, Severity } from "../domain/models";
import { engine } from "../services";
import { useStore } from "../store/store";

export function Card({ children, className = "" }: { children: ReactNode; className?: string }) {
  return <div className={`rounded-3xl bg-white p-5 shadow-sm ring-1 ring-black/5 ${className}`}>{children}</div>;
}

export function PageTitle({ children, action }: { children: ReactNode; action?: ReactNode }) {
  return (
    <div className="mb-4 flex items-center justify-between gap-3">
      <h1 className="text-3xl font-bold text-primary">{children}</h1>
      {action}
    </div>
  );
}

export function Button({ children, onClick, disabled, variant = "primary", className = "" }: {
  children: ReactNode; onClick?: () => void; disabled?: boolean; variant?: "primary" | "outline" | "text" | "accent"; className?: string;
}) {
  const styles = {
    primary: "bg-primary text-white hover:bg-primary/90",
    accent: "bg-accent text-ink hover:bg-accent/90",
    outline: "border border-primary/40 text-primary hover:bg-primary/5",
    text: "text-primary hover:bg-primary/5",
  }[variant];
  return (
    <button onClick={onClick} disabled={disabled}
      className={`min-h-11 rounded-full px-5 py-2 font-medium transition disabled:cursor-not-allowed disabled:opacity-40 ${styles} ${className}`}>
      {children}
    </button>
  );
}

export function SourceBadge({ source }: { source: AiSource }) {
  return source === "ON_DEVICE" ? (
    <span className="rounded-full bg-primary px-3 py-1 text-sm font-medium text-white" aria-label="Answered on your device">🔒 On-device</span>
  ) : (
    <span className="rounded-full bg-[#3B5B8C] px-3 py-1 text-sm font-medium text-white" aria-label="Answered by the cloud model">☁️ Cloud</span>
  );
}

export function Notice({ children, tone = "info", onDismiss }: { children: ReactNode; tone?: "info" | "error"; onDismiss?: () => void }) {
  return (
    <div role="status" className={`flex items-start gap-3 rounded-2xl p-4 ${tone === "error" ? "bg-red-50 text-red-900" : "bg-primary/10 text-ink"}`}>
      <div className="flex-1">{children}</div>
      {onDismiss && <button className="font-medium text-primary" onClick={onDismiss}>OK</button>}
    </div>
  );
}

const ACTION_LABEL: Record<CareAction, string> = { monitor: "👀 Monitor", clean: "🧽 Clean", repair: "🔧 Repair", replace: "♻️ Replace", call_pro: "📞 Call a pro" };
const SEVERITY_COLOR: Record<Severity, string> = { low: "#2E7D32", medium: "#8D6E00", high: "#C75000", urgent: "#B3261E" };

export function urgencyLabel(days: number) {
  if (days <= 0) return "Today";
  if (days === 1) return "Within 1 day";
  return days < 60 ? `Within ${days} days` : `Within ${Math.round(days / 30)} months`;
}

export function DiagnosisCard({ d, source, latencyMs }: { d: Diagnosis; source: AiSource; latencyMs: number }) {
  return (
    <Card className="space-y-3">
      <div className="flex items-center gap-3">
        <h2 className="flex-1 text-xl font-semibold">{d.item}</h2>
        <SourceBadge source={source} />
      </div>
      <div className="inline-block rounded-2xl bg-primary px-5 py-3 text-2xl font-bold text-white">{ACTION_LABEL[d.action]}</div>
      <div className="flex flex-wrap items-center gap-3">
        <span className="rounded-full px-3 py-1 text-sm font-medium text-white" style={{ background: SEVERITY_COLOR[d.severity] }}>
          {d.severity.charAt(0).toUpperCase() + d.severity.slice(1)} severity
        </span>
        <span>⏱ {urgencyLabel(d.urgencyDays)}</span>
      </div>
      {d.summary && <p>{d.summary}</p>}
      {d.steps.length > 0 && (
        <div>
          <h3 className="font-semibold">{d.diy ? "DIY steps" : "What to do"}</h3>
          <ol className="list-decimal pl-6">{d.steps.map((s, i) => <li key={i}>{s}</li>)}</ol>
        </div>
      )}
      {d.safetyNote && <p className="rounded-xl bg-accent/25 p-3">⚠️ {d.safetyNote}</p>}
      <p className="text-sm text-ink/60">{d.category} · {d.condition} · {latencyMs} ms</p>
    </Card>
  );
}

const REASON_LABEL: Record<string, string> = { address: "address", person: "people", id_number: "ID numbers", valuables: "valuables", security: "security", health: "health", other: "personal info" };

/** Explicit consent before any text goes to the cloud, showing the Privacy Router verdict. */
export function ConsentDialog({ verdict, onSend, onKeep }: { verdict: PrivacyVerdict; onSend: (text: string) => void; onKeep: () => void }) {
  const [message, text, label] =
    verdict.kind === "safe"
      ? ["✅ On-device privacy check passed. Only this text will be sent (no photos):", verdict.text, "Send"]
      : verdict.kind === "sensitive"
        ? [`🔒 Sensitive content detected (${verdict.reasons.map((r) => REASON_LABEL[r]).join(", ")}). You can send a redacted version instead:`, verdict.sanitizedText, "Send redacted"]
        : ["The on-device privacy check isn't available, so this text is treated as sensitive. Send it anyway? Only this text will be sent (no photos):", verdict.text, "Send anyway"];
  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4" role="dialog" aria-modal="true" aria-labelledby="consent-title">
      <div className="w-full max-w-md space-y-4 rounded-3xl bg-white p-6 shadow-xl">
        <h2 id="consent-title" className="text-xl font-semibold">Use the cloud for this?</h2>
        <p>{message}</p>
        <p className="italic">“{text}”</p>
        <div className="flex justify-end gap-2">
          <Button variant="text" onClick={onKeep}>Keep on device</Button>
          <Button onClick={() => onSend(text)}>{label}</Button>
        </div>
      </div>
    </div>
  );
}

export const KEPT_ON_DEVICE = "🔒 Kept on device (sensitive). Nothing was sent to the cloud.";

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

  return (
    <div className="space-y-2 rounded-2xl bg-primary/10 p-4">
      {status === null && <p>Checking on-device AI…</p>}
      {status === "AVAILABLE" && <p>🔒 On-device AI (Gemini Nano) is ready. Scans run privately in this browser, even offline.</p>}
      {(status === "DOWNLOADABLE" || status === "DOWNLOADING") && (
        <>
          <p>The on-device model (Gemini Nano) isn't downloaded yet. It can take a few minutes.</p>
          {progress === null
            ? <Button onClick={download}>Download on-device model</Button>
            : <progress className="w-full" value={progress} max={1} aria-label="Model download progress" />}
        </>
      )}
      {status === "UNAVAILABLE" && (
        <div className="space-y-1">
          <p>On-device AI isn't available in this browser, so text can use the cloud model with your OK. Photos stay on your device.</p>
          <details className="text-sm">
            <summary className="cursor-pointer font-medium text-primary">How to enable Gemini Nano in Chrome</summary>
            <ol className="list-decimal pl-5">
              <li>Use desktop Chrome 139 or newer.</li>
              <li>Open <code>chrome://flags/#prompt-api-for-gemini-nano-multimodal-input</code> and set it to <b>Enabled</b>.</li>
              <li>Restart Chrome and reload Home Care.</li>
            </ol>
          </details>
        </div>
      )}
      {error && <p className="text-sm text-red-800">{error}</p>}
    </div>
  );
}

export function DebugPanel() {
  const entries = useStore((s) => s.debug);
  return (
    <div className="rounded-2xl bg-ink p-4 font-mono text-sm text-white">
      <p className="mb-1 font-sans font-semibold">AI debug log</p>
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
