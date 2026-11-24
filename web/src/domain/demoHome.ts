import type { HomeItem, PlannedTask } from "./models";

/** Same demo home as the Kotlin apps: AC, fridge, water heater, inverter, water tank, roof. */
export const DUE_OFFSETS = [-3, 12, 60, 0, 25, 2, 90, -1, 30, 5, 45, 14, 1, 120, 7];

export function demoHome(year: number): Array<[Omit<HomeItem, "id">, PlannedTask[]]> {
  const item = (name: string, category: HomeItem["category"], brand: string | null, age: number, lastCondition: HomeItem["lastCondition"], powerInfo: string | null): Omit<HomeItem, "id"> =>
    ({ name, category, brand, model: null, manufactureYear: year - age, powerInfo, lastCondition });
  const t = (title: string, intervalDays: number, diy: boolean, why: string): PlannedTask => ({ title, intervalDays, diy, why });
  return [
    [item("Split AC unit (bedroom)", "hvac", "Generic", 4, "dirty", "12,000 BTU, 220 V"), [
      t("Clean AC filter", 30, true, "Dirty filters waste energy and grow mold."),
      t("Clear condensate drain", 90, true, "Prevents leaks and water damage."),
      t("Professional AC service", 365, false, "Checks refrigerant and electrical parts."),
    ]],
    [item("Refrigerator", "appliance", null, 7, "worn", "115 V"), [
      t("Vacuum condenser coils", 180, true, "Clean coils keep the fridge efficient."),
      t("Check door gaskets", 90, true, "Leaky seals waste power during outages."),
    ]],
    [item("Electric water heater", "plumbing", null, 9, "worn", "40 gal, 4500 W"), [
      t("Flush sediment from tank", 365, true, "Sediment shortens heater life."),
      t("Test pressure relief valve", 180, false, "A stuck valve is a safety risk."),
    ]],
    [item("Inverter + batteries", "electrical", null, 3, "good", "3 kW, 4x 12 V"), [
      t("Check battery terminals", 30, true, "Corrosion reduces backup time."),
      t("Top up battery water", 60, true, "Flooded batteries need distilled water."),
      t("Full discharge test", 180, false, "Confirms real backup capacity."),
    ]],
    [item("Water tank (cistern)", "plumbing", null, 10, "unknown", "1,000 L"), [
      t("Wash and disinfect tank", 180, false, "Keeps stored water safe to use."),
      t("Inspect lid and overflow screen", 30, true, "Stops mosquitoes and debris."),
    ]],
    [item("Roof", "roof", null, 15, "worn", null), [
      t("Clean gutters and drains", 90, true, "Blocked drains cause leaks in heavy rain."),
      t("Seal roof before rainy season", 365, false, "Prevents leaks and hurricane damage."),
    ]],
  ];
}
