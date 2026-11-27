import { fileToAiImage } from "../ai/webAiEngine";
import { repairSubject } from "../domain/logics";
import { sessions, useSession } from "../store/session";
import { useStore } from "../store/store";
import { Banner, Button, ConsentDialog, DebugPanel, DiagnosisCard, KEPT_ON_DEVICE, ModelStatus, PageTitle, PRIVACY_PROMISE, Section } from "../ui/components";

export function ScanPage() {
  const settings = useStore((s) => s.settings);
  // State lives in the session store so it survives switching tabs and reloading the page.
  const { photo, note, result, message, consent, saved, pending } = useSession((s) => s.scan);
  const busy = pending !== null || consent !== null;
  const scan = sessions.scan;
  const pick = async (f: File | undefined) => { if (f) scan.setPhoto(await fileToAiImage(f)); };

  return (
    <div className="space-y-8">
      <PageTitle subtitle="Photograph or describe anything in your home to get a diagnosis and a care plan.">Scan</PageTitle>
      <ModelStatus />

      <Section title="Photo" footer="The photo is analyzed on this device and never uploaded. It is kept in this browser until you start a new scan.">
        {photo ? (
          <div>
            <img src={photo.previewUrl} alt="Selected photo" className="h-64 w-full object-cover" />
            <div className="flex gap-1 p-2">
              <label className="inline-flex h-10 cursor-pointer items-center rounded-xl px-3 text-sm font-semibold text-primary hover:bg-primary/5">
                Replace
                <input type="file" accept="image/*" className="sr-only"
                  onChange={(e) => { void pick(e.target.files?.[0]); e.target.value = ""; }} />
              </label>
              <Button variant="danger" onClick={() => scan.setPhoto(null)}>Remove</Button>
            </div>
          </div>
        ) : (
          <label className="m-3 flex h-36 cursor-pointer flex-col items-center justify-center rounded-xl border border-line bg-surface focus-within:outline-2 focus-within:outline-primary hover:bg-primary/5">
            <span className="font-semibold text-primary">Add a photo</span>
            <span className="text-sm text-muted">Choose an image from this computer or phone</span>
            <input type="file" accept="image/*" className="sr-only" aria-label="Add a photo to scan"
              onChange={(e) => { void pick(e.target.files?.[0]); e.target.value = ""; }} />
          </label>
        )}
      </Section>

      <label className="block">
        <span className="mb-2 block px-1 text-xs font-semibold tracking-[0.08em] text-muted uppercase">{photo ? "Note (optional)" : "Description"}</span>
        <textarea value={note} onChange={(e) => scan.setNote(e.target.value)} rows={3}
          placeholder="For example: the AC drips water and smells musty"
          className="w-full rounded-2xl border border-line bg-card p-4 focus:outline-2 focus:outline-primary" />
      </label>

      {!photo && !note && (
        <div className="-mt-4 flex flex-wrap gap-2">
          {["The AC drips water and smells musty", "Inverter battery looks swollen", "Brown stain on the ceiling after rain"].map((s) => (
            <button key={s} onClick={() => scan.setNote(s)} className="rounded-xl border border-line bg-card px-3 py-2 text-sm hover:border-primary hover:text-primary">{s}</button>
          ))}
        </div>
      )}
      <Button onClick={scan.analyze} disabled={busy || (!photo && !note.trim())} className="w-full">
        {busy ? "Analyzing" : "Diagnose"}
      </Button>

      {message && (
        <Banner title={message.tone === "critical" ? "Could not diagnose" : "Private"} tone={message.tone} onDismiss={scan.dismiss}>
          {message.text}
        </Banner>
      )}
      {result && (
        <div className="animate-rise space-y-3">
          <DiagnosisCard d={result.value} source={result.source} latencyMs={result.latencyMs} />
          <div className="grid grid-cols-2 gap-3">
            <Button variant="secondary" disabled={saved.task}
              onClick={scan.addTask}>
              {saved.task ? "Task added" : "Add to tasks"}
            </Button>
            <Button variant="secondary" disabled={saved.item}
              onClick={scan.saveItem}>
              {saved.item ? "Item saved" : "Save item"}
            </Button>
          </div>
          {/* Cloud preferred, text only: the photo never leaves the device. */}
          <Button className="w-full" onClick={() => sessions.repair.open(repairSubject.fromDiagnosis(result.value))}>Repair or replace?</Button>
          <Button variant="quiet" onClick={scan.startOver}>New scan</Button>
        </div>
      )}
      <p className="text-sm text-muted">{PRIVACY_PROMISE}</p>
      {consent && (
        <ConsentDialog verdict={consent}
          onSend={scan.consentSend}
          onKeep={() => scan.consentKeep(KEPT_ON_DEVICE)} />
      )}
      {settings.showDebug && <DebugPanel />}
    </div>
  );
}
