import { useState } from "react";
import { fileToAiImage } from "../ai/webAiEngine";
import type { Condition, LabelReading } from "../domain/models";
import { TaskScheduler } from "../domain/scheduler";
import { repairSubject } from "../domain/logics";
import { sessions, useSession } from "../store/session";
import { store, useStore } from "../store/store";
import { Banner, Button, categoryLabel, Chip, ConsentDialog, EmptyState, KEPT_ON_DEVICE, Modal, PageTitle, Section, SourceLabel, type Tone } from "../ui/components";

const CONDITION_TONE: Record<Condition, Tone> = { good: "positive", worn: "caution", dirty: "caution", damaged: "warning", failing: "critical", unknown: "neutral" };

export function HomePage() {
  const items = useStore((s) => s.items);
  // State lives in the session store so it survives switching tabs and reloading the page.
  const { adding, message, pendingPlan, plan, consent } = useSession((s) => s.home);
  const home = sessions.home;
  const planning = pendingPlan?.itemId ?? (consent?.for.kind === "plan" ? consent.for.itemId : null);
  const setMessage = home.setMessage;

  const year = new Date().getFullYear();
  return (
    <div className="space-y-8">
      <PageTitle subtitle="Everything in your home that needs care." action={<Button variant="secondary" onClick={home.openAdd}>Add item</Button>}>My Home</PageTitle>
      {message && <Banner tone="brand" onDismiss={() => setMessage(null)}>{message}</Banner>}
      {items.length === 0 && (
        <EmptyState title="No items yet" body="Add appliances and parts of your home by reading their label, or load a sample home to explore.">
          <Button variant="secondary" onClick={() => { store.loadDemoHome(); setMessage("Sample home loaded with maintenance tasks."); }}>Load sample home</Button>
          <Button onClick={home.openAdd}>Add item</Button>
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
                <span className="flex flex-wrap">
                  <Button variant="quiet" disabled={planning === item.id} onClick={() => home.generatePlan(item.id)}>
                    {planning === item.id ? "Planning" : "Care plan"}
                  </Button>
                  <Button variant="quiet" onClick={() => sessions.repair.open(repairSubject.fromItem(item))}>Repair or replace?</Button>
                </span>
                <Button variant="danger" onClick={() => store.deleteItem(item.id)}>Remove</Button>
              </div>
            </div>
          ))}
        </Section>
      )}
      {items.length > 0 && <Button variant="quiet" onClick={() => store.loadDemoHome()}>Load sample home</Button>}

      {adding && <AddItemDialog />}
      {plan && (
        <Modal title="Maintenance plan" badge={<SourceLabel source={plan.source} />} onClose={home.discardPlan}>
          <ul className="space-y-3">
            {plan.tasks.map((t, i) => (
              <li key={i}>
                <label className="flex cursor-pointer items-start gap-3">
                  <input type="checkbox" className="mt-1 h-4 w-4 accent-[var(--color-primary)]" checked={plan.selected.includes(i)} onChange={() => home.togglePlanTask(i)} />
                  <span><span className="block font-semibold">{t.title}</span>
                    <span className="block text-xs font-semibold text-primary">{TaskScheduler.intervalLabel(t.intervalDays)} · {t.diy ? "DIY" : "Professional"}</span>
                    {t.why && <span className="block text-sm text-muted">{t.why}</span>}</span>
                </label>
              </li>
            ))}
          </ul>
          <div className="flex justify-end gap-2">
            <Button variant="quiet" onClick={home.discardPlan}>Discard</Button>
            <Button disabled={plan.selected.length === 0} onClick={home.acceptPlan}>
              {plan.selected.length === 1 ? "Add 1 task" : `Add ${plan.selected.length} tasks`}
            </Button>
          </div>
        </Modal>
      )}
      {consent && (
        <ConsentDialog verdict={consent.verdict}
          onSend={home.consentSend}
          onKeep={() => home.consentKeep(KEPT_ON_DEVICE)} />
      )}
    </div>
  );
}

function AddItemDialog() {
  const { draft, pendingLabel, consent } = useSession((s) => s.home);
  const { photo, text, reading, error } = draft;
  const busy = pendingLabel !== null || consent?.for.kind === "label";
  const home = sessions.home;

  return (
    <Modal title={reading ? "Review details" : "Add from label"} badge={reading && <SourceLabel source={reading.source} />} onClose={home.closeAdd}>
      {!reading ? (
        <>
          <p className="text-muted">Photograph the nameplate or type what the label says. Brand, model, year and power are extracted automatically.</p>
          <label className="flex h-12 cursor-pointer items-center justify-center rounded-xl border border-line text-sm font-semibold text-primary hover:bg-primary/5">
            {photo ? "Label photo selected" : "Choose label photo"}
            <input type="file" accept="image/*" className="sr-only"
              onChange={async (e) => { const f = e.target.files?.[0]; if (f) home.setLabelPhoto((await fileToAiImage(f)).image); }} />
          </label>
          <input value={text} onChange={(e) => home.setLabelText(e.target.value)} aria-label={photo ? "Optional note" : "Label text"}
            placeholder="Samsung RT38 refrigerator, 2019, 115 V" className="w-full rounded-xl border border-line p-3 focus:outline-2 focus:outline-primary" />
          {error && <p className="text-sm text-critical">{error}</p>}
          <div className="flex justify-end gap-2">
            <Button variant="quiet" onClick={home.closeAdd}>Cancel</Button>
            <Button disabled={busy || (!photo && !text.trim())} onClick={home.readLabel}>{busy ? "Reading label" : "Read label"}</Button>
          </div>
        </>
      ) : (
        <LabelReview reading={reading.value} onChange={home.editLabel} onCancel={home.closeAdd} onSave={home.saveLabel} />
      )}
    </Modal>
  );
}

function LabelReview({ reading, onChange, onSave, onCancel }: {
  reading: LabelReading; onChange: (r: LabelReading) => void; onSave: (r: LabelReading) => void; onCancel: () => void;
}) {
  // Edits go to the session so they survive leaving the page; the AI's name is kept until edited.
  const [original] = useState(reading.name);
  const r = reading;
  const setR = onChange;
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
        <Button onClick={() => onSave({ ...r, name: r.name.trim() || original })}>Save item</Button>
      </div>
    </>
  );
}
