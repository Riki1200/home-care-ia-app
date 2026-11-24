import { useState } from "react";
import type { AiImage, AiSource } from "../ai/types";
import { fileToAiImage } from "../ai/webAiEngine";
import { userMessage } from "../domain/logics";
import type { Category, HomeItem, LabelReading, PlannedTask, PrivacyVerdict } from "../domain/models";
import { TaskScheduler } from "../domain/scheduler";
import { homeCareAi } from "../services";
import { store, useStore } from "../store/store";
import { Button, Card, ConsentDialog, KEPT_ON_DEVICE, Notice, PageTitle, SourceBadge } from "../ui/components";

const EMOJI: Record<Category, string> = { appliance: "🧊", plumbing: "🚰", electrical: "🔌", hvac: "❄️", structure: "🧱", roof: "🏠", furniture: "🛋️", vehicle: "🚗", garden: "🌿", other: "📦" };

export function HomePage() {
  const items = useStore((s) => s.items);
  const settings = useStore((s) => s.settings);
  const [adding, setAdding] = useState(false);
  const [message, setMessage] = useState<string | null>(null);
  const [planning, setPlanning] = useState<string | null>(null);
  const [plan, setPlan] = useState<{ itemId: string; tasks: PlannedTask[]; source: AiSource } | null>(null);
  const [consent, setConsent] = useState<{ verdict: PrivacyVerdict; run: (text: string) => void } | null>(null);

  /** Runs on-device, or after the Privacy Router + consent when the cloud is needed. */
  const withGate = async (text: string, block: (text: string, cloud: boolean) => void, onCancel: () => void) => {
    const d = await homeCareAi.decide(text, settings);
    if (d.kind === "onDevice") block(text, false);
    else if (d.kind === "cloud") block(d.text, true);
    else if (d.kind === "consent") setConsent({ verdict: d.verdict, run: (t) => block(t, true) });
    else { onCancel(); setMessage("On-device AI isn't available and Settings are set to \"On-device only\"."); }
  };

  const generatePlan = (item: HomeItem) => {
    setPlanning(item.id);
    withGate(`${item.name}, ${item.category}, ${item.lastCondition}`, async (_t, cloud) => {
      try {
        const r = await homeCareAi.plan(item, settings.languageCode, cloud);
        setPlan({ itemId: item.id, tasks: r.value, source: r.source });
      } catch (e) {
        setMessage(userMessage(e, false));
      } finally {
        setPlanning(null);
      }
    }, () => setPlanning(null));
  };

  const year = new Date().getFullYear();
  return (
    <div className="space-y-4">
      <PageTitle action={<Button onClick={() => setAdding(true)}>+ Add item</Button>}>My Home</PageTitle>
      {message && <Notice onDismiss={() => setMessage(null)}>{message}</Notice>}
      {items.length === 0 && (
        <Card className="space-y-3 text-center">
          <p className="text-4xl">🏠</p>
          <p className="text-lg font-semibold">Your home inventory is empty</p>
          <p>Add appliances by snapping their label, or load a demo home to explore Home Care.</p>
          <Button variant="accent" onClick={() => { store.loadDemoHome(); setMessage("Demo home loaded with maintenance tasks."); }}>Load demo home</Button>
        </Card>
      )}
      <div className="grid gap-3 md:grid-cols-2">
        {items.map((item) => (
          <Card key={item.id} className="space-y-2">
            <div className="flex gap-3">
              <span className="text-3xl" aria-hidden>{EMOJI[item.category]}</span>
              <div>
                <h2 className="text-lg font-semibold">{item.name}</h2>
                <p className="text-sm text-ink/70">
                  {[item.brand, item.model, item.manufactureYear ? `${Math.max(0, year - item.manufactureYear)} years old` : null, item.powerInfo].filter(Boolean).join(" · ")}
                </p>
                <p className="text-sm text-ink/70">Condition: {item.lastCondition}</p>
              </div>
            </div>
            <div className="flex gap-2">
              <Button variant="outline" disabled={planning === item.id} onClick={() => generatePlan(item)}>
                {planning === item.id ? "Planning…" : "Maintenance plan"}
              </Button>
              <Button variant="text" onClick={() => store.deleteItem(item.id)}>Delete</Button>
            </div>
          </Card>
        ))}
      </div>
      {items.length > 0 && <Button variant="text" onClick={() => store.loadDemoHome()}>Load demo home</Button>}

      {adding && <AddItemDialog withGate={withGate} onClose={() => setAdding(false)} onSaved={() => { setAdding(false); setMessage("Item saved."); }} />}
      {plan && (
        <Modal title="Maintenance plan" badge={<SourceBadge source={plan.source} />}>
          <ul className="space-y-2">
            {plan.tasks.map((t, i) => (
              <li key={i}><p className="font-semibold">{t.title}</p>
                <p className="text-sm text-ink/70">{TaskScheduler.intervalLabel(t.intervalDays)} · {t.diy ? "DIY" : "Pro"} · {t.why}</p></li>
            ))}
          </ul>
          <div className="flex justify-end gap-2">
            <Button variant="text" onClick={() => setPlan(null)}>Discard</Button>
            <Button onClick={() => { store.addPlannedTasks(plan.itemId, plan.tasks); setMessage(`${plan.tasks.length} tasks added to your plan.`); setPlan(null); }}>
              Add {plan.tasks.length} tasks
            </Button>
          </div>
        </Modal>
      )}
      {consent && (
        <ConsentDialog verdict={consent.verdict}
          onSend={(t) => { const run = consent.run; setConsent(null); run(t); }}
          onKeep={() => { setConsent(null); setPlanning(null); setMessage(KEPT_ON_DEVICE); }} />
      )}
    </div>
  );
}

function Modal({ title, badge, children }: { title: string; badge?: React.ReactNode; children: React.ReactNode }) {
  return (
    <div className="fixed inset-0 z-40 flex items-center justify-center bg-black/40 p-4" role="dialog" aria-modal="true">
      <div className="max-h-[90vh] w-full max-w-md space-y-4 overflow-y-auto rounded-3xl bg-white p-6 shadow-xl">
        <div className="flex items-center gap-3"><h2 className="flex-1 text-xl font-semibold">{title}</h2>{badge}</div>
        {children}
      </div>
    </div>
  );
}

function AddItemDialog({ withGate, onClose, onSaved }: {
  withGate: (text: string, block: (text: string, cloud: boolean) => void, onCancel: () => void) => void;
  onClose: () => void; onSaved: () => void;
}) {
  const settings = useStore((s) => s.settings);
  const [photo, setPhoto] = useState<AiImage | null>(null);
  const [text, setText] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [reading, setReading] = useState<{ value: LabelReading; source: AiSource } | null>(null);

  const read = (note: string, cloud: boolean) => {
    homeCareAi.readLabel({ image: photo ?? undefined, note, allowPhotoToCloud: settings.allowPhotosToCloud, textCloudConsent: cloud })
      .then((r) => setReading({ value: r.value, source: r.source }))
      .catch((e) => setError(userMessage(e, !!photo)))
      .finally(() => setBusy(false));
  };

  return (
    <Modal title={reading ? "Check the details" : "Add from label"} badge={reading && <SourceBadge source={reading.source} />}>
      {!reading ? (
        <>
          <p>Snap the appliance nameplate, or type what the label says.</p>
          <label className="block cursor-pointer rounded-full border border-primary/40 px-4 py-2 text-center text-primary">
            {photo ? "✓ Label photo selected" : "📷 Pick label photo"}
            <input type="file" accept="image/*" className="sr-only"
              onChange={async (e) => { const f = e.target.files?.[0]; if (f) setPhoto((await fileToAiImage(f)).image); }} />
          </label>
          <input value={text} onChange={(e) => setText(e.target.value)} aria-label={photo ? "Optional note" : "Label text"}
            placeholder="e.g. Samsung RT38 refrigerator 2019 115V" className="w-full rounded-2xl border border-ink/20 p-3" />
          {error && <p className="text-red-800">{error}</p>}
          <div className="flex justify-end gap-2">
            <Button variant="text" onClick={onClose}>Cancel</Button>
            <Button disabled={busy || (!photo && !text.trim())} onClick={() => {
              setBusy(true); setError(null);
              if (photo) read(text, false); else withGate(text, read, () => setBusy(false));
            }}>{busy ? "Reading label…" : "Read label"}</Button>
          </div>
        </>
      ) : (
        <LabelReview reading={reading.value} onCancel={onClose} onSave={(r) => { store.saveFromLabel(r); onSaved(); }} />
      )}
    </Modal>
  );
}

function LabelReview({ reading, onSave, onCancel }: { reading: LabelReading; onSave: (r: LabelReading) => void; onCancel: () => void }) {
  const [r, setR] = useState(reading);
  const field = (label: string, value: string, set: (v: string) => void) => (
    <label className="block"><span className="text-sm font-medium">{label}</span>
      <input value={value} onChange={(e) => set(e.target.value)} className="w-full rounded-xl border border-ink/20 p-2" /></label>
  );
  return (
    <>
      {field("Name", r.name, (v) => setR({ ...r, name: v }))}
      {field("Brand", r.brand ?? "", (v) => setR({ ...r, brand: v || null }))}
      {field("Model", r.model ?? "", (v) => setR({ ...r, model: v || null }))}
      {field("Year made", r.manufactureYear?.toString() ?? "", (v) => setR({ ...r, manufactureYear: Number(v.replace(/\D/g, "").slice(0, 4)) || null }))}
      <div className="flex justify-end gap-2">
        <Button variant="text" onClick={onCancel}>Cancel</Button>
        <Button onClick={() => onSave({ ...r, name: r.name.trim() || reading.name })}>Save item</Button>
      </div>
    </>
  );
}
