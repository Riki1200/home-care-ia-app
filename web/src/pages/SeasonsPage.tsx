import { SEASONS, SEASON_INFO, type Priority } from "../domain/models";
import { sessions, useSession } from "../store/session";
import { useStore } from "../store/store";
import { Banner, Button, Chip, ConsentDialog, PageTitle, Section, SourceLabel, type Tone } from "../ui/components";

const PRIORITY: Record<Priority, { label: string; tone: Tone }> = {
  high: { label: "High", tone: "critical" },
  medium: { label: "Medium", tone: "caution" },
  low: { label: "Low", tone: "neutral" },
};

/** Season Mode: Hurricane / Rainy season / Power outage checklists, personalized from the inventory. */
export function SeasonsPage() {
  const itemCount = useStore((s) => s.items.length);
  const { selected, checklists, pending, consent, error } = useSession((s) => s.season);
  const season = sessions.season;
  const checklist = checklists[selected];
  const pendingHere = pending?.season === selected;
  const info = SEASON_INFO[selected];

  return (
    <div className="space-y-6">
      <PageTitle subtitle="Preparation checklists personalized from your home inventory.">Seasons</PageTitle>

      <div className="flex rounded-xl bg-[color-mix(in_srgb,var(--color-line)_45%,transparent)] p-1" role="tablist">
        {SEASONS.map((s) => (
          <button key={s} role="tab" aria-selected={selected === s} onClick={() => season.select(s)}
            className={`h-9 flex-1 truncate rounded-lg px-2 text-sm font-semibold transition ${selected === s ? "bg-card text-ink shadow-sm" : "text-muted hover:text-ink"}`}>
            {SEASON_INFO[s].title}
          </button>
        ))}
      </div>

      <div key={selected} className="animate-rise">
        <Section title={info.title} footer={itemCount === 0
          ? "Add items in My Home for a checklist that fits your home."
          : `Personalized from ${itemCount} items in My Home. Only item names and categories are used.`}>
          <p className="p-5">{info.blurb}</p>
        </Section>
      </div>

      {pendingHere && (
        <div className="flex items-center gap-3 rounded-2xl border border-line bg-card p-5" role="status">
          <span className="h-4 w-4 animate-spin rounded-full border-2 border-primary border-t-transparent" />
          <span className="font-semibold">Preparing your checklist</span>
        </div>
      )}
      {error && <Banner title="No checklist yet" tone="critical" onDismiss={season.dismissError}>{error}</Banner>}

      {!checklist && !pendingHere && (
        <Button className="w-full" disabled={!!pending} onClick={() => season.generate(selected)}>Create checklist</Button>
      )}

      {checklist && (
        <>
          <div className="space-y-2">
            <p><span className="text-4xl font-extrabold">{checklist.done.length}</span>
              <span className="text-muted"> of {checklist.items.length} ready</span></p>
            <div className="h-1.5 overflow-hidden rounded-full bg-primary/10">
              <div className="h-full rounded-full bg-primary transition-[width] duration-500"
                style={{ width: `${checklist.items.length ? (checklist.done.length / checklist.items.length) * 100 : 0}%` }} />
            </div>
          </div>
          <Section title="Checklist" footer={`Created ${checklist.createdOn}. High priority first. Add a step to Tasks to schedule it.`}>
            {checklist.items.map((step, i) => {
              const done = checklist.done.includes(i);
              const added = checklist.added.includes(i);
              return (
                <div key={i} className="px-5 py-3">
                  <label className="flex cursor-pointer items-start gap-3">
                    <input type="checkbox" className="mt-1 h-4 w-4 accent-[var(--color-primary)]" checked={done} onChange={() => season.toggle(selected, i)} />
                    <span className="flex-1">
                      <span className={`block font-semibold ${done ? "text-muted line-through" : ""}`}>{step.title}</span>
                      {step.itemRef && <span className="block text-sm text-muted">{step.itemRef}</span>}
                    </span>
                    <Chip tone={PRIORITY[step.priority].tone}>{PRIORITY[step.priority].label}</Chip>
                  </label>
                  {!done && (
                    <div className="pl-7">
                      <Button variant="quiet" disabled={added} onClick={() => season.addToTasks(selected, i)}>{added ? "Added to Tasks" : "Add to tasks"}</Button>
                    </div>
                  )}
                </div>
              );
            })}
          </Section>
          <div className="flex items-center gap-3">
            <SourceLabel source={checklist.source} />
            <span className="text-xs text-muted">{checklist.latencyMs} ms</span>
            <span className="flex-1" />
            <Button variant="quiet" disabled={!!pending} onClick={() => season.generate(selected)}>{pendingHere ? "Updating" : "Create again"}</Button>
          </div>
        </>
      )}

      {consent && <ConsentDialog verdict={consent.verdict} onSend={season.consentSend} onKeep={() => void season.consentKeep()} />}
    </div>
  );
}
