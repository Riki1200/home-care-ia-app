import type { RepairRecommendation } from "../domain/models";
import { sessions, useSession } from "../store/session";
import { Banner, Button, ConsentDialog, Modal, SourceLabel } from "./components";

const HEADLINE: Record<RepairRecommendation, { text: string; color: string }> = {
  repair: { text: "Repair it", color: "var(--color-primary)" },
  replace: { text: "Replace it", color: "var(--color-warning)" },
  monitor: { text: "Keep an eye on it", color: "var(--color-positive)" },
};

/** "Repair or replace?" sheet, opened from Scan and My Home and shown above any page. */
export function RepairDialog() {
  const { subject, open, pending, consent, advice, error } = useSession((s) => s.repair);
  const repair = sessions.repair;
  if (!open || !subject) return null;
  if (consent) return <ConsentDialog verdict={consent} onSend={repair.consentSend} onKeep={() => void repair.consentKeep()} />;

  return (
    <Modal title="Repair or replace?" badge={advice && <SourceLabel source={advice.source} />} onClose={repair.close}>
      <p className="-mt-2 text-muted">{subject.title}</p>
      {pending && !advice && (
        <div className="flex items-center gap-3 py-2" role="status">
          <span className="h-4 w-4 animate-spin rounded-full border-2 border-primary border-t-transparent" />
          <span>Comparing repair and replacement. Only a short text description is used, never photos.</span>
        </div>
      )}
      {error && <Banner title="No advice yet" tone="critical">{error}</Banner>}
      {advice && (
        <div className="animate-rise space-y-4">
          <div>
            <p className="text-[11px] font-semibold tracking-[0.08em] text-muted uppercase">Recommendation</p>
            <p className="text-2xl font-extrabold" style={{ color: HEADLINE[advice.value.recommendation].color }}>
              {HEADLINE[advice.value.recommendation].text}
            </p>
          </div>
          <div className="grid grid-cols-2 gap-3">
            {([["Repair", advice.value.repairCostRange, "repair"], ["Replace", advice.value.replaceCostRange, "replace"]] as const).map(([label, value, kind]) => (
              <div key={label} className={`rounded-xl p-3 ${advice.value.recommendation === kind ? "bg-primary/10" : "bg-[color-mix(in_srgb,var(--color-line)_45%,transparent)]"}`}>
                <p className={`text-xs font-semibold ${advice.value.recommendation === kind ? "text-primary" : "text-muted"}`}>{label}</p>
                <p className="font-semibold">{value}</p>
              </div>
            ))}
          </div>
          <p className="text-sm text-muted">Rough estimates. Prices vary by location and installer.</p>
          <p>{advice.value.reasoning}</p>
          {advice.value.upgrades.length > 0 && (
            <div className="space-y-2">
              <p className="text-[11px] font-semibold tracking-[0.08em] text-muted uppercase">Upgrades worth considering</p>
              {advice.value.upgrades.map((u) => (
                <div key={u.title}><p className="font-semibold">{u.title}</p>{u.benefit && <p className="text-sm text-muted">{u.benefit}</p>}</div>
              ))}
            </div>
          )}
          {advice.value.safety && <Banner title="Safety" tone="critical">{advice.value.safety}</Banner>}
          <p className="text-xs text-muted">Answered in {advice.latencyMs} ms</p>
        </div>
      )}
      <div className="flex justify-end gap-2">
        {error && <Button variant="quiet" onClick={repair.retry}>Try again</Button>}
        <Button onClick={repair.close}>Done</Button>
      </div>
    </Modal>
  );
}
