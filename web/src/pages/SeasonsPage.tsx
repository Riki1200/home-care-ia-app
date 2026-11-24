import { Card, PageTitle } from "../ui/components";

/** Season Mode (Hurricane / Rainy season / Power outage) is implemented in Milestone 6. */
export function SeasonsPage() {
  return (
    <div className="space-y-4">
      <PageTitle>Seasons</PageTitle>
      <Card>🌀 Hurricane · 🌧️ Rainy season · 🔦 Power outage checklists, personalized from your home inventory. Coming soon.</Card>
    </div>
  );
}
