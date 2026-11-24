import { useState } from "react";
import type { AiImage, AiResult } from "../ai/types";
import { fileToAiImage } from "../ai/webAiEngine";
import { userMessage } from "../domain/logics";
import type { Diagnosis, PrivacyVerdict } from "../domain/models";
import { homeCareAi } from "../services";
import { store, useStore } from "../store/store";
import { Button, ConsentDialog, DebugPanel, DiagnosisCard, KEPT_ON_DEVICE, ModelStatus, Notice, PageTitle } from "../ui/components";

export function ScanPage() {
  const settings = useStore((s) => s.settings);
  const [photo, setPhoto] = useState<{ image: AiImage; previewUrl: string } | null>(null);
  const [note, setNote] = useState("");
  const [busy, setBusy] = useState(false);
  const [result, setResult] = useState<AiResult<Diagnosis> | null>(null);
  const [message, setMessage] = useState<{ text: string; tone: "info" | "error" } | null>(null);
  const [consent, setConsent] = useState<PrivacyVerdict | null>(null);
  const [saved, setSaved] = useState({ item: false, task: false });

  const run = async (text: string, textCloudConsent: boolean) => {
    setBusy(true);
    try {
      const r = await homeCareAi.diagnose({
        image: photo?.image, note: text, lang: settings.languageCode,
        allowPhotoToCloud: settings.allowPhotosToCloud, textCloudConsent,
      });
      setResult(r);
    } catch (e) {
      setMessage({ text: userMessage(e, !!photo), tone: "error" });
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
    else setMessage({ text: "On-device AI isn't available and Settings are set to \"On-device only\".", tone: "error" });
  };

  return (
    <div className="space-y-4">
      <PageTitle>Scan</PageTitle>
      <p>🔒 Photos of your home never leave your device. Only anonymous text descriptions go to the cloud, and only if you allow it.</p>
      <ModelStatus />

      <label className="flex h-56 cursor-pointer items-center justify-center overflow-hidden rounded-3xl border border-primary/30 bg-white text-lg focus-within:ring-2 focus-within:ring-primary">
        {photo ? <img src={photo.previewUrl} alt="Selected photo" className="h-full w-full object-cover" /> : <span>📷 Tap to pick a photo</span>}
        <input type="file" accept="image/*" className="sr-only" aria-label="Pick a photo to scan"
          onChange={async (e) => { const f = e.target.files?.[0]; if (f) { setPhoto(await fileToAiImage(f)); setResult(null); } e.target.value = ""; }} />
      </label>
      {photo && <Button variant="text" onClick={() => setPhoto(null)}>Remove photo</Button>}

      <label className="block">
        <span className="mb-1 block font-medium">{photo ? "Optional note" : "Describe the problem"}</span>
        <textarea value={note} onChange={(e) => setNote(e.target.value)} rows={2}
          placeholder="e.g. AC drips water and smells musty"
          className="w-full rounded-2xl border border-ink/20 bg-white p-3 focus:outline-2 focus:outline-primary" />
      </label>

      <Button onClick={analyze} disabled={busy || (!photo && !note.trim())} className="w-full">
        {busy ? "Analyzing…" : "Diagnose"}
      </Button>

      {message && <Notice tone={message.tone} onDismiss={() => setMessage(null)}>{message.text}</Notice>}
      {result && (
        <>
          <DiagnosisCard d={result.value} source={result.source} latencyMs={result.latencyMs} />
          <div className="flex gap-2">
            <Button variant="outline" className="flex-1" disabled={saved.task}
              onClick={() => { store.addTaskFromDiagnosis(result.value); setSaved((s) => ({ ...s, task: true })); }}>
              {saved.task ? "✓ Task added" : "Add to tasks"}
            </Button>
            <Button variant="outline" className="flex-1" disabled={saved.item}
              onClick={() => { store.saveFromDiagnosis(result.value); setSaved((s) => ({ ...s, item: true })); }}>
              {saved.item ? "✓ Item saved" : "Save item"}
            </Button>
          </div>
        </>
      )}
      {consent && (
        <ConsentDialog verdict={consent}
          onSend={(text) => { setConsent(null); run(text, true); }}
          onKeep={() => { setConsent(null); setMessage({ text: KEPT_ON_DEVICE, tone: "info" }); }} />
      )}
      {settings.showDebug && <DebugPanel />}
    </div>
  );
}
