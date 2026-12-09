export const CYCLE_LENGTH = 28;
export const DEFAULT_PERIOD_DURATION = 5;

// Calculate personalized cycle phases
export function buildPhases(
  cycleLength = CYCLE_LENGTH,
  periodDuration = DEFAULT_PERIOD_DURATION
) {
  const ovulationDay = Math.max(
    cycleLength - 14,
    periodDuration + 2
  );

  return [
    {
      name: "Menstrual",
      from: 1,
      to: periodDuration,
      color: "#DB788A",
      title: "Your period",
      description:
        "Your uterine lining sheds. You may experience bleeding, cramps or tiredness.",
    },
    {
      name: "Follicular",
      from: periodDuration + 1,
      to: ovulationDay - 1,
      color: "#E8B48E",
      title: "Preparing an egg",
      description:
        "Your body prepares an egg for release. You may notice changes in energy.",
    },
    {
      name: "Ovulation",
      from: ovulationDay,
      to: ovulationDay + 2,
      color: "#91BEB0",
      title: "Egg release",
      description:
        "An ovary may release an egg around this time. The exact timing can vary.",
    },
    {
      name: "Luteal",
      from: ovulationDay + 3,
      to: cycleLength,
      color: "#B28AA8",
      title: "Before your next period",
      description:
        "Your body prepares for a possible pregnancy. You may experience PMS symptoms.",
    },
  ].map((phase) => ({
    ...phase,
    range: `Day ${phase.from}-${phase.to}`,
  }));
}

// Identify the current estimated phase
export function phaseForDay(
  day,
  cycleLength = CYCLE_LENGTH,
  periodDuration = DEFAULT_PERIOD_DURATION
) {
  const phases = buildPhases(
    cycleLength,
    periodDuration
  );

  return (
    phases.find(
      (phase) =>
        day >= phase.from && day <= phase.to
    ) || phases[phases.length - 1]
  );
}