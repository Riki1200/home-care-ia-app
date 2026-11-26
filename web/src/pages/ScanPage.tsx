import { useState } from "react";
import type { AiImage, AiResult } from "../ai/types";
import { fileToAiImage } from "../ai/webAiEngine";
import { userMessage } from "../domain/logics";
import type { Diagnosis, PrivacyVerdict } from "../domain/models";
import { homeCareAi } from "../services";
import { store, useStore } from "../store/store";
import { Banner, Button, ConsentDialog, DebugPanel, DiagnosisCard, KEPT_ON_DEVICE, ModelStatus, PageTitle, PRIVACY_PROMISE, Section } from "../ui/components";

export function ScanPage() {
  const settings = useStore((s) => s.settings);
  const [photo, setPhoto] = useState<{ image: AiImage; previewUrl: string } | null>(null);
  const [note, setNote] = useState("");
  const [busy, setBusy] = useState(false);
  const [result, setResult] = useState<AiResult<Diagnosis> | null>(null);
  const [message, setMessage] = useState<{ text: string; tone: "brand" | "critical" } | null>(null);
  const [consent, setConsent] = useState<PrivacyVerdict | null>(null);
  const [saved, setSaved] = useState({ item: false, task: false });

  const run = async (text: string, textCloudConsent: boolean) => {
    setBusy(true);
    try {
      setResult(await homeCareAi.diagnose({
        image: photo?.image, note: text, lang: settings.languageCode,
        allowPhotoToCloud: settings.allowPhotosToCloud, textCloudConsent,
      }));
    } catch (e) {
      setMessage({ text: userMessage(e, !!photo), tone: "critical" });
    } finally {
      setBusy(false);
    }
  };

  const analyze = async () => {
    setResult(null); setMessage(null); setSaved({ item: false, task: false });
    // Photos never go through the cloud gate: they follow the "photos to cloud" setting.
    if (photo) return run(note, false);
    setBusy(true);
    const decision = await homeCareAi.decide(note, settings);
    if (decision.kind === "onDevice") return run(note, false);
    if (decision.kind === "cloud") return run(decision.text, true);
    setBusy(false);
    if (decision.kind === "consent") setConsent(decision.verdict);
    else setMessage({ text: "The on-device model isn't available and AI processing is set to On-device only.", tone: "critical" });
  };

  return (
    <div className="space-y-8">
      <PageTitle subtitle="Photograph or describe anything in your home to get a diagnosis and a care plan.">Scan</PageTitle>
      <ModelStatus />

      <Section title="Photo" footer="The photo is analyzed on this device and is never stored or uploaded.">
        {photo ? (
          <div>
            <img src={photo.previewUrl} alt="Selected photo" className="h-64 w-full object-cover" />
            <div className="flex gap-1 p-2">
              <label className="inline-flex h-10 cursor-pointer items-center rounded-xl px-3 text-sm font-semibold text-primary hover:bg-primary/5">
                Replace
                <input type="file" accept="image/*" className="sr-only"
                  onChange={async (e) => { const f = e.target.files?.[0]; if (f) { setPhoto(await fileToAiImage(f)); setResult(null); } e.target.value = ""; }} />
              </label>
              <Button variant="danger" onClick={() => setPhoto(null)}>Remove</Button>
            </div>
          </div>
        ) : (
          <label className="m-3 flex h-36 cursor-pointer flex-col items-center justify-center rounded-xl border border-line bg-surface focus-within:outline-2 focus-within:outline-primary hover:bg-primary/5">
            <span className="font-semibold text-primary">Add a photo</span>
            <span className="text-sm text-muted">Choose an image from this computer or phone</span>
            <input type="file" accept="image/*" className="sr-only" aria-label="Add a photo to scan"
              onChange={async (e) => { const f = e.target.files?.[0]; if (f) { setPhoto(await fileToAiImage(f)); setResult(null); } e.target.value = ""; }} />
          </label>
        )}
      </Section>

      <label className="block">
        <span className="mb-2 block px-1 text-xs font-semibold tracking-[0.08em] text-muted uppercase">{photo ? "Note (optional)" : "Description"}</span>
        <textarea value={note} onChange={(e) => setNote(e.target.value)} rows={3}
          placeholder="For example: the AC drips water and smells musty"
          className="w-full rounded-2xl border border-line bg-card p-4 focus:outline-2 focus:outline-primary" />
      </label>

      {!photo && !note && (
        <div className="-mt-4 flex flex-wrap gap-2">
          {["The AC drips water and smells musty", "Inverter battery looks swollen", "Brown stain on the ceiling after rain"].map((s) => (
            <button key={s} onClick={() => setNote(s)} className="rounded-xl border border-line bg-card px-3 py-2 text-sm hover:border-primary hover:text-primary">{s}</button>
          ))}
        </div>
      )}
      <Button onClick={analyze} disabled={busy || (!photo && !note.trim())} className="w-full">
        {busy ? "Analyzing" : "Diagnose"}
      </Button>

      {message && (
        <Banner title={message.tone === "critical" ? "Could not diagnose" : "Private"} tone={message.tone} onDismiss={() => setMessage(null)}>
          {message.text}
        </Banner>
      )}
      {result && (
        <div className="animate-rise space-y-3">
          <DiagnosisCard d={result.value} source={result.source} latencyMs={result.latencyMs} />
          <div className="grid grid-cols-2 gap-3">
            <Button variant="secondary" disabled={saved.task}
              onClick={() => { store.addTaskFromDiagnosis(result.value); setSaved((s) => ({ ...s, task: true })); }}>
              {saved.task ? "Task added" : "Add to tasks"}
            </Button>
            <Button variant="secondary" disabled={saved.item}
              onClick={() => { store.saveFromDiagnosis(result.value); setSaved((s) => ({ ...s, item: true })); }}>
              {saved.item ? "Item saved" : "Save item"}
            </Button>
          </div>
        </div>
      )}
      <p className="text-sm text-muted">{PRIVACY_PROMISE}</p>
      {consent && (
        <ConsentDialog verdict={consent}
          onSend={(text) => { setConsent(null); run(text, true); }}
          onKeep={() => { setConsent(null); setMessage({ text: KEPT_ON_DEVICE, tone: "brand" }); }} />
      )}
      {settings.showDebug && <DebugPanel />}
    </div>
  );
}
