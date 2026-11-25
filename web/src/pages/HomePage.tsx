import { useState } from "react";
import type { AiImage, AiSource } from "../ai/types";
import { fileToAiImage } from "../ai/webAiEngine";
import { userMessage } from "../domain/logics";
import type { Condition, HomeItem, LabelReading, PlannedTask, PrivacyVerdict } from "../domain/models";
import { TaskScheduler } from "../domain/scheduler";
import { homeCareAi } from "../services";
import { store, useStore } from "../store/store";
import { Banner, Button, categoryLabel, Chip, ConsentDialog, EmptyState, KEPT_ON_DEVICE, Modal, PageTitle, Section, SourceLabel, type Tone } from "../ui/components";

const CONDITION_TONE: Record<Condition, Tone> = { good: "positive", worn: "caution", dirty: "caution", damaged: "warning", failing: "critical", unknown: "neutral" };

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
    <div className="space-y-8">
      <PageTitle subtitle="Everything in your home that needs care." action={<Button variant="secondary" onClick={() => setAdding(true)}>Add item</Button>}>My Home</PageTitle>
      {message && <Banner tone="brand" onDismiss={() => setMessage(null)}>{message}</Banner>}
      {items.length === 0 && (
        <EmptyState title="No items yet" body="Add appliances and parts of your home by reading their label, or load a sample home to explore.">
          <Button variant="secondary" onClick={() => { store.loadDemoHome(); setMessage("Sample home loaded with maintenance tasks."); }}>Load sample home</Button>
          <Button onClick={() => setAdding(true)}>Add item</Button>
        </EmptyState>
      )}
      {items.length > 0 && (
        <Section title="Inventory" footer={`${items.length} items. Generate a maintenance plan to add recurring tasks.`}>
          {items.map((item) => (
            <div key={item.id} className="px-5 pt-4 pb-2">
              <div className="flex items-start gap-3">
                <div className="flex-1">
                  <p className="font-semibold">{item.name}</p>
                  <p className="text-sm text-muted">
                    {[categoryLabel(item.category) === item.name ? null : categoryLabel(item.category), item.brand, item.model,
                      item.manufactureYear ? `${Math.max(0, year - item.manufactureYear)} years old` : null, item.powerInfo].filter(Boolean).join(" · ")}
                  </p>
                </div>
                <Chip tone={CONDITION_TONE[item.lastCondition]}>{item.lastCondition.charAt(0).toUpperCase() + item.lastCondition.slice(1)}</Chip>
              </div>
              <div className="flex justify-between">
                <Button variant="quiet" disabled={planning === item.id} onClick={() => generatePlan(item)}>
                  {planning === item.id ? "Planning" : "Maintenance plan"}
                </Button>
                <Button variant="danger" onClick={() => store.deleteItem(item.id)}>Remove</Button>
              </div>
            </div>
          ))}
        </Section>
      )}
      {items.length > 0 && <Button variant="quiet" onClick={() => store.loadDemoHome()}>Load sample home</Button>}

      {adding && <AddItemDialog withGate={withGate} onClose={() => setAdding(false)} onSaved={() => { setAdding(false); setMessage("Item saved."); }} />}
      {plan && (
        <Modal title="Maintenance plan" badge={<SourceLabel source={plan.source} />} onClose={() => setPlan(null)}>
          <ul className="space-y-3">
            {plan.tasks.map((t, i) => (
              <li key={i}><p className="font-semibold">{t.title}</p>
                <p className="text-xs font-semibold text-primary">{TaskScheduler.intervalLabel(t.intervalDays)} · {t.diy ? "DIY" : "Professional"}</p>
                {t.why && <p className="text-sm text-muted">{t.why}</p>}</li>
            ))}
          </ul>
          <div className="flex justify-end gap-2">
            <Button variant="quiet" onClick={() => setPlan(null)}>Discard</Button>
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
    <Modal title={reading ? "Review details" : "Add from label"} badge={reading && <SourceLabel source={reading.source} />} onClose={onClose}>
      {!reading ? (
        <>
          <p className="text-muted">Photograph the nameplate or type what the label says. Brand, model, year and power are extracted automatically.</p>
          <label className="flex h-12 cursor-pointer items-center justify-center rounded-xl border border-line text-sm font-semibold text-primary hover:bg-primary/5">
            {photo ? "Label photo selected" : "Choose label photo"}
            <input type="file" accept="image/*" className="sr-only"
              onChange={async (e) => { const f = e.target.files?.[0]; if (f) setPhoto((await fileToAiImage(f)).image); }} />
          </label>
          <input value={text} onChange={(e) => setText(e.target.value)} aria-label={photo ? "Optional note" : "Label text"}
            placeholder="Samsung RT38 refrigerator, 2019, 115 V" className="w-full rounded-xl border border-line p-3 focus:outline-2 focus:outline-primary" />
          {error && <p className="text-sm text-critical">{error}</p>}
          <div className="flex justify-end gap-2">
            <Button variant="quiet" onClick={onClose}>Cancel</Button>
            <Button disabled={busy || (!photo && !text.trim())} onClick={() => {
              setBusy(true); setError(null);
              if (photo) read(text, false); else withGate(text, read, () => setBusy(false));
            }}>{busy ? "Reading label" : "Read label"}</Button>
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
    <label className="block"><span className="text-xs font-semibold tracking-[0.08em] text-muted uppercase">{label}</span>
      <input value={value} onChange={(e) => set(e.target.value)} className="mt-1 w-full rounded-xl border border-line p-2.5 focus:outline-2 focus:outline-primary" /></label>
  );
  return (
    <>
      {field("Name", r.name, (v) => setR({ ...r, name: v }))}
      {field("Brand", r.brand ?? "", (v) => setR({ ...r, brand: v || null }))}
      {field("Model", r.model ?? "", (v) => setR({ ...r, model: v || null }))}
      {field("Year made", r.manufactureYear?.toString() ?? "", (v) => setR({ ...r, manufactureYear: Number(v.replace(/\D/g, "").slice(0, 4)) || null }))}
      <div className="flex justify-end gap-2">
        <Button variant="quiet" onClick={onCancel}>Cancel</Button>
        <Button onClick={() => onSave({ ...r, name: r.name.trim() || reading.name })}>Save item</Button>
      </div>
    </>
  );
}
