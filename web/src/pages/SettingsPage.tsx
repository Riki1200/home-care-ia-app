import type { InferencePreference } from "../domain/models";
import { store, useStore } from "../store/store";
import { PageTitle, PRIVACY_PROMISE, Section } from "../ui/components";

const PREFS: Array<[InferencePreference, string, string]> = [
  ["AUTO", "Automatic", "On-device first. Ask before any text is sent to the cloud."],
  ["ON_DEVICE_ONLY", "On-device only", "Never use the cloud."],
  ["CLOUD_ALLOWED", "Cloud allowed", "Text that passes the privacy check can use the cloud without asking."],
];

function Toggle({ label, desc, checked, onChange }: { label: string; desc: string; checked: boolean; onChange: (v: boolean) => void }) {
  return (
    <label className="flex cursor-pointer items-center gap-4 px-5 py-4">
      <span className="flex-1"><span className="block">{label}</span><span className="text-sm text-muted">{desc}</span></span>
      <input type="checkbox" role="switch" checked={checked} onChange={(e) => onChange(e.target.checked)}
        className="relative h-7 w-12 cursor-pointer appearance-none rounded-full bg-line transition before:absolute before:top-0.5 before:left-0.5 before:h-6 before:w-6 before:rounded-full before:bg-white before:shadow before:transition checked:bg-primary checked:before:translate-x-5" />
    </label>
  );
}

export function SettingsPage() {
  const s = useStore((st) => st.settings);
  return (
    <div className="space-y-8">
      <PageTitle>Settings</PageTitle>
      <Section title="AI processing" footer="Text is always checked on this device for personal details before it can be sent to the cloud.">
        {PREFS.map(([value, label, desc]) => (
          <label key={value} className="flex cursor-pointer items-center gap-4 px-5 py-4">
            <span className="flex-1"><span className="block">{label}</span><span className="text-sm text-muted">{desc}</span></span>
            <input type="radio" name="inference" checked={s.inference === value} onChange={() => store.updateSettings({ inference: value })} className="h-5 w-5 accent-primary" />
          </label>
        ))}
      </Section>
      <Section title="Privacy" footer={PRIVACY_PROMISE}>
        <Toggle label="Allow photos to the cloud" desc="Off by default. When off, photos are only analyzed in this browser." checked={s.allowPhotosToCloud} onChange={(v) => store.updateSettings({ allowPhotosToCloud: v })} />
      </Section>
      <Section title="Developer">
        <Toggle label="Show AI call log" desc="Shows which model answered each request and how long it took." checked={s.showDebug} onChange={(v) => store.updateSettings({ showDebug: v })} />
      </Section>
    </div>
  );
}
