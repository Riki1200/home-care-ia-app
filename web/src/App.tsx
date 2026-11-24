import { useState } from "react";
import { isFirebaseConfigured } from "./firebase/app";
import { HomePage } from "./pages/HomePage";
import { Onboarding } from "./pages/Onboarding";
import { ScanPage } from "./pages/ScanPage";
import { SeasonsPage } from "./pages/SeasonsPage";
import { SettingsPage } from "./pages/SettingsPage";
import { TasksPage } from "./pages/TasksPage";
import { useStore } from "./store/store";
import { useOnline } from "./ui/components";

const TABS = [
  { id: "scan", label: "Scan", icon: "📷", page: ScanPage },
  { id: "home", label: "My Home", icon: "🏠", page: HomePage },
  { id: "tasks", label: "Tasks", icon: "✅", page: TasksPage },
  { id: "seasons", label: "Seasons", icon: "🌀", page: SeasonsPage },
  { id: "settings", label: "Settings", icon: "⚙️", page: SettingsPage },
] as const;

export default function App() {
  const onboarded = useStore((s) => s.settings.onboarded);
  const [tab, setTab] = useState<(typeof TABS)[number]["id"]>("scan");
  const online = useOnline();
  if (!onboarded) return <Onboarding />;
  const Page = TABS.find((t) => t.id === tab)!.page;

  return (
    <div className="min-h-screen md:flex">
      <nav aria-label="Main" className="fixed inset-x-0 bottom-0 z-30 flex justify-around border-t border-ink/10 bg-white md:static md:w-60 md:flex-col md:justify-start md:gap-1 md:border-t-0 md:border-r md:p-4">
        <p className="hidden px-3 pb-6 text-xl font-bold text-primary md:block">🏠 Home Care</p>
        {TABS.map((t) => (
          <button key={t.id} onClick={() => setTab(t.id)} aria-current={tab === t.id ? "page" : undefined}
            className={`flex min-h-14 flex-1 flex-col items-center justify-center whitespace-nowrap rounded-2xl px-1 text-xs md:flex-none md:flex-row md:justify-start md:gap-3 md:px-4 md:text-base ${tab === t.id ? "bg-primary/15 font-semibold text-primary" : "text-ink/80 hover:bg-primary/5"}`}>
            <span className="text-xl" aria-hidden>{t.icon}</span>{t.label}
          </button>
        ))}
      </nav>
      <main className="mx-auto w-full max-w-3xl flex-1 p-4 pb-28 md:p-8">
        {!online && <p role="status" className="mb-3 rounded-2xl bg-accent/30 p-3">📴 You're offline. On-device features keep working; cloud features will wait.</p>}
        {!isFirebaseConfigured && (
          <p role="status" className="mb-3 rounded-2xl bg-accent/30 p-3">
            Firebase isn't configured for this build (see <code>web/.env.example</code>). Inventory and tasks work; AI calls need Firebase.
          </p>
        )}
        <Page />
      </main>
    </div>
  );
}
