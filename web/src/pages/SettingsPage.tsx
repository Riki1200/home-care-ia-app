import type { InferencePreference } from "../domain/models";
import { store, useStore } from "../store/store";
import { Card, PageTitle } from "../ui/components";

const PREFS: Array<[InferencePreference, string, string]> = [
  ["AUTO", "Auto", "On-device first. Ask me before any text goes to the cloud."],
  ["ON_DEVICE_ONLY", "On-device only", "Never use the cloud."],
  ["CLOUD_ALLOWED", "Cloud allowed", "Text that passes the on-device privacy check can use the cloud without asking."],
];

export function SettingsPage() {
  const s = useStore((st) => st.settings);
  const toggle = (label: string, desc: string, checked: boolean, onChange: (v: boolean) => void) => (
    <label className="flex cursor-pointer items-center gap-4 py-2">
      <span className="flex-1"><span className="block">{label}</span><span className="text-sm text-ink/70">{desc}</span></span>
      <input type="checkbox" role="switch" checked={checked} onChange={(e) => onChange(e.target.checked)} className="h-6 w-6 accent-primary" />
    </label>
  );
  return (
    <div className="space-y-4">
      <PageTitle>Settings</PageTitle>
      <Card className="space-y-2">
        <h2 className="font-semibold">AI preference</h2>
        {PREFS.map(([value, label, desc]) => (
          <label key={value} className="flex cursor-pointer items-start gap-3 py-1">
            <input type="radio" name="inference" checked={s.inference === value} onChange={() => store.updateSettings({ inference: value })} className="mt-1 h-5 w-5 accent-primary" />
            <span><span className="block">{label}</span><span className="text-sm text-ink/70">{desc}</span></span>
          </label>
        ))}
      </Card>
      <Card className="divide-y divide-ink/10">
        {toggle("Allow photos to the cloud", "Off by default. When off, photos are only analyzed in this browser.", s.allowPhotosToCloud, (v) => store.updateSettings({ allowPhotosToCloud: v }))}
        {toggle("Show AI debug panel", "Shows which model answered (on-device or cloud) and latency.", s.showDebug, (v) => store.updateSettings({ showDebug: v }))}
      </Card>
      <p>🔒 Photos of your home never leave your device. Only anonymous text descriptions go to the cloud, and only if you allow it.</p>
    </div>
  );
}
