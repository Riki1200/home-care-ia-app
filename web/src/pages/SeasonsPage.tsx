import { Chip, PageTitle, Section } from "../ui/components";

/** Season Mode (Hurricane / Rainy season / Power outage) checklists are implemented in Milestone 6. */
export function SeasonsPage() {
  const seasons: Array<[string, string]> = [
    ["Hurricane season", "Secure the roof, water and backup power before storms."],
    ["Rainy season", "Gutters, drains, leaks and mold prevention."],
    ["Power outage", "Inverter, batteries, food and water readiness."],
  ];
  return (
    <div className="space-y-8">
      <PageTitle subtitle="Preparation checklists personalized from your home inventory.">Seasons</PageTitle>
      <Section title="Seasons">
        {seasons.map(([title, body]) => (
          <div key={title} className="space-y-1 p-5">
            <p className="font-semibold">{title}</p>
            <p className="text-sm text-muted">{body}</p>
            <Chip>Coming soon</Chip>
          </div>
        ))}
      </Section>
    </div>
  );
}
