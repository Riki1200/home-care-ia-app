import { getFirebaseApp, isFirebaseConfigured } from "./firebase/app";

getFirebaseApp();

const NAV = ["Scan", "My Home", "Tasks", "Seasons", "Settings"] as const;

export default function App() {
  return (
    <div className="min-h-screen md:flex">
      <nav
        aria-label="Main"
        className="flex gap-1 overflow-x-auto bg-primary p-3 text-white md:w-56 md:flex-col md:p-4"
      >
        <span className="mr-4 font-semibold md:mb-6 md:text-xl">🏠 Home Care</span>
        {NAV.map((item) => (
          <button key={item} className="rounded-xl px-3 py-2 text-left hover:bg-white/10">
            {item}
          </button>
        ))}
      </nav>
      <main className="flex-1 p-6">
        <h1 className="text-2xl font-semibold text-primary">Your home's private AI caretaker</h1>
        <p className="mt-3 max-w-prose rounded-2xl bg-white p-4 shadow-sm">
          🔒 Photos of your home never leave your device. Only anonymous text descriptions go to the
          cloud, and only if you allow it.
        </p>
        {!isFirebaseConfigured && (
          <p role="status" className="mt-4 rounded-2xl bg-accent/20 p-4">
            Firebase is not configured yet. Copy <code>web/.env.example</code> to{" "}
            <code>web/.env.local</code> and fill in your project values.
          </p>
        )}
      </main>
    </div>
  );
}
