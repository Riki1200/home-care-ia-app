import { useState } from "react";
import { store } from "../store/store";
import { Button, Card, ModelStatus } from "../ui/components";

const STEPS = [
  { emoji: "🏠", title: "Your home's private AI caretaker", body: "Snap a photo of anything in your home (an AC filter, a pipe, the roof) and get an instant diagnosis: clean, repair, replace or call a pro." },
  { emoji: "🔒", title: "Private by design", body: "Photos of your home never leave your device. Only anonymous text descriptions go to the cloud, and only if you allow it." },
  { emoji: "⚡", title: "On-device AI", body: "Home Care runs Gemini Nano right in Chrome, so it works even offline. Check its status below." },
];

export function Onboarding() {
  const [step, setStep] = useState(0);
  const s = STEPS[step];
  const last = step === STEPS.length - 1;
  return (
    <div className="mx-auto flex min-h-screen max-w-lg flex-col justify-center gap-6 p-6">
      <div className="flex gap-2" aria-label={`Step ${step + 1} of ${STEPS.length}`}>
        {STEPS.map((_, i) => <span key={i} className={`h-2 flex-1 rounded-full ${i <= step ? "bg-primary" : "bg-primary/20"}`} />)}
      </div>
      <Card className="space-y-4 text-center">
        <p className="text-6xl" aria-hidden>{s.emoji}</p>
        <h1 className="text-2xl font-bold text-primary">{s.title}</h1>
        <p className="text-lg">{s.body}</p>
        {last && <div className="text-left"><ModelStatus /></div>}
      </Card>
      <Button onClick={() => (last ? store.updateSettings({ onboarded: true }) : setStep(step + 1))}>
        {last ? "Get started" : "Continue"}
      </Button>
    </div>
  );
}
