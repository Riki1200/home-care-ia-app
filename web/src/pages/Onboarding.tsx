import { useState } from "react";
import { store } from "../store/store";
import { Button, ModelStatus, PRIVACY_PROMISE } from "../ui/components";

const STEPS = [
  { kicker: "Home Care", title: "Your home's private AI caretaker", body: "Photograph anything in your home, from an AC filter to the roof, and get an instant diagnosis: clean, repair, replace or call a professional." },
  { kicker: "Privacy", title: "Private by design", body: PRIVACY_PROMISE },
  { kicker: "On-device AI", title: "Runs in your browser", body: "Home Care uses Gemini Nano in Chrome, so diagnoses stay on this device and keep working offline." },
];

export function Onboarding() {
  const [step, setStep] = useState(0);
  const s = STEPS[step];
  const last = step === STEPS.length - 1;
  return (
    <div className="mx-auto flex min-h-screen max-w-lg flex-col justify-center gap-8 p-6">
      <div className="flex gap-2" aria-label={`Step ${step + 1} of ${STEPS.length}`}>
        {STEPS.map((_, i) => <span key={i} className={`h-1 flex-1 rounded-full ${i <= step ? "bg-primary" : "bg-line"}`} />)}
      </div>
      <div className="space-y-3">
        <p className="text-xs font-semibold tracking-[0.12em] text-primary uppercase">{s.kicker}</p>
        <h1 className="text-4xl font-extrabold tracking-tight">{s.title}</h1>
        <p className="text-lg text-muted">{s.body}</p>
      </div>
      {last && <ModelStatus />}
      <div className="flex gap-3">
        {step > 0 && <Button variant="secondary" onClick={() => setStep(step - 1)}>Back</Button>}
        <Button className="flex-1" onClick={() => (last ? store.updateSettings({ onboarded: true }) : setStep(step + 1))}>
          {last ? "Get started" : "Continue"}
        </Button>
      </div>
    </div>
  );
}
