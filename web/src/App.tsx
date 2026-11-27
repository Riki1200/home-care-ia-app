import { isFirebaseConfigured } from "./firebase/app";
import { HomePage } from "./pages/HomePage";
import { Onboarding } from "./pages/Onboarding";
import { ScanPage } from "./pages/ScanPage";
import { SeasonsPage } from "./pages/SeasonsPage";
import { SettingsPage } from "./pages/SettingsPage";
import { TasksPage } from "./pages/TasksPage";
import { sessions, useSession } from "./store/session";
import { useStore } from "./store/store";
import { Banner, useOnline } from "./ui/components";
import { RepairDialog } from "./ui/RepairDialog";

const TABS = [
  { id: "scan", label: "Scan", page: ScanPage },
  { id: "home", label: "My Home", page: HomePage },
  { id: "tasks", label: "Tasks", page: TasksPage },
  { id: "seasons", label: "Seasons", page: SeasonsPage },
  { id: "settings", label: "Settings", page: SettingsPage },
] as const;

export default function App() {
  const onboarded = useStore((s) => s.settings.onboarded);
  // The open tab is remembered, so a reload returns to it.
  const tab = useSession((s) => s.tab);
  const setTab = sessions.setTab;
  const online = useOnline();
  // ?screenshot hides setup banners for marketing screenshots.
  const screenshot = new URLSearchParams(location.search).has("screenshot");
  if (!onboarded) return <Onboarding />;
  const Page = (TABS.find((t) => t.id === tab) ?? TABS[0]).page;

  return (
    <div className="min-h-screen md:flex">
      <nav aria-label="Main" className="fixed inset-x-0 bottom-0 z-30 flex justify-around border-t border-line bg-card/90 px-2 pt-2 pb-[max(0.5rem,env(safe-area-inset-bottom))] backdrop-blur-xl md:sticky md:top-0 md:h-screen md:w-64 md:flex-col md:justify-start md:gap-1 md:border-t-0 md:border-r md:bg-transparent md:p-6 md:backdrop-blur-none">
        <div className="hidden pb-8 md:block">
          <p className="text-xl font-extrabold tracking-tight text-primary">Home Care</p>
          <p className="text-sm text-muted">Private AI caretaker</p>
        </div>
        {TABS.map((t) => (
          <button key={t.id} onClick={() => setTab(t.id)} aria-current={tab === t.id ? "page" : undefined}
            className={`h-11 flex-1 rounded-xl px-2 text-xs font-semibold whitespace-nowrap transition md:flex-none md:px-4 md:text-left md:text-[15px] ${tab === t.id ? "bg-primary-soft text-primary" : "text-muted hover:bg-primary/5 hover:text-ink"}`}>
            {t.label}
          </button>
        ))}
      </nav>
      <main className="mx-auto w-full max-w-2xl flex-1 px-5 pt-8 pb-28 md:px-10 md:pt-14">
        {!online && <div className="mb-6"><Banner title="Offline" tone="caution">On-device features keep working. Cloud features will wait until you're back online.</Banner></div>}
        {!isFirebaseConfigured && !screenshot && (
          <div className="mb-6"><Banner title="Demo mode" tone="caution">Firebase isn't configured for this build (see web/.env.example). Inventory and tasks work; AI calls need Firebase.</Banner></div>
        )}
        <div key={tab} className="animate-rise"><Page /></div>
      </main>
      <RepairDialog />
    </div>
  );
}
