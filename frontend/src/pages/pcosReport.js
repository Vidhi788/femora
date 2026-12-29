import { trackerRows } from "./pcosTracker.js";
export const flags = [
  ["breathing", "Difficulty breathing"],
  ["chest", "Chest pain"],
  ["faint", "Fainting or near fainting"],
  ["bleeding", "Very heavy bleeding (soaking a pad every hour)"],
  ["pain", "Severe pelvic or lower abdominal pain"],
  ["pregnancyPain", "Possible pregnancy with pelvic pain or bleeding"],
];
export const symptoms = [
  ["weightGain", "Recent weight gain"],
  ["hairGrowth", "Excess facial or body hair"],
  ["skinDarkening", "Darkened skin patches"],
  ["hairLoss", "Scalp hair thinning"],
  ["pimples", "Persistent acne"],
];
export const summaries = {
  STRONG_MATCH:
    "You reported both a cycle timing concern and extra coarse facial or body hair. These two features can occur together in PCOS. Other conditions can cause them too.",
  SOME_MATCH:
    "Some of your cycle, hair or skin changes overlap with PCOS. The details below show which ones. Each can also have other causes.",
  FEW_MATCH:
    "You reported few of the cycle, hair or acne changes this checker looks for. Weight changes, skin patches and family history alone cannot establish PCOS.",
  INSUFFICIENT:
    "Uncertain answers or your current health context limit how we can interpret this pattern. Only confirm answers you know.",
};
export const labels = {
  STRONG_MATCH: "Significant PCOS symptom match",
  SOME_MATCH: "Some PCOS-associated symptoms",
  FEW_MATCH: "Few PCOS-associated symptoms",
  URGENT: "Seek urgent care",
  REVIEW: "Clinical review recommended",
  NO_REPORTED_SIGNS: "No main symptoms reported",
  INSUFFICIENT: "Insufficient information for a symptom match",
  OUT_OF_RANGE: "Age-specific review",
  PREGNANCY_CONTEXT: "Pregnancy-related guidance",
  EXISTING_DIAGNOSIS: "Existing PCOS care",
  PROMPT_REVIEW: "Prompt clinical review",
};
const names = {
  family: "Family history of PCOS",
  nursing: "Breastfeeding or recent childbirth",
  length: "Usual cycle length",
  changed: "Recent change in timing",
  tracking: "Tracker details",
  confirmed: "Profile confirmed",
  age: "Age",
  pregnancy: "Pregnancy possible",
  diagnosis: "Prior PCOS diagnosis",
  medication: "Hormonal medication",
  menarche: "Years since first period",
  cycle: "Cycle pattern",
  gap90: "Gap over 90 days",
  frequency: "Periods in past year",
  rapid: "Rapid hair changes",
  research: "Research inference",
  flags: "Safety flags",
  ...Object.fromEntries(symptoms),
};
const displayValues = {
  first: "Less than one year",
  oneToThree: "1 to under 3 years",
  na: "Not applicable",
  confirmed: "Confirmed",
  partial: "Incomplete or corrected",
  skip: "Skipped",
  short: "Under 21 days",
  usual: "21–35 days",
  long: "36–45 days",
  veryLong: "Over 45 days",
  varies: "Varies widely",
  true: "Yes",
  false: "No",
  yes: "Yes",
  no: "No",
  unknown: "Not sure",
  null: "Not sure",
  regular: "Predictable",
  irregular: "Unpredictable",
  eightplus: "8 or more",
  under8: "Fewer than 8",
  under3: "Less than 3 years",
  over3: "3 years or more",
  not_run: "Not performed",
  completed: "Completed",
  unavailable: "Unavailable",
  above: "Completed",
  below: "Completed",
  none: "None reported",
};
export const displayValue = (v) =>
  v == null ? "Not sure" : (displayValues[String(v)] ?? String(v));
export const displayLabel = (k) =>
  names[k] ||
  {
    gap: "Gap over 90 days",
    height: "Height (cm)",
    weight: "Weight (kg)",
    bmi: "BMI",
  }[k] ||
  k;
export function answerRows(s) {
  const values = parseAnswers(s);
  return String(s || "")
    .split(";")
    .filter((x) => x.includes("="))
    .flatMap((x) => {
      const i = x.indexOf("=");
      const k = x.slice(0, i),
        v = x.slice(i + 1);
      if (k === "snapshot")
        return values.tracking === "skip" ? [] : trackerRows(v);
      if (k === "flags" && v === "none")
        return [["Urgent symptoms", "None reported"]];
      if (k === "flags")
        return [
          [
            "Urgent symptoms",
            v
              .split(",")
              .map((id) => new Map(flags).get(id) || id)
              .join(", "),
          ],
        ];
      return k === "research" ? [] : [[displayLabel(k), displayValue(v)]];
    });
}

function parseAnswers(s) {
  return Object.fromEntries(
    String(s || "")
      .split(";")
      .filter((pair) => pair.includes("="))
      .map((pair) => pair.split("=")),
  );
}

export function reportSections(report) {
  const a = parseAnswers(report.answers);
  const stats = [],
    groups = [];
  if (report.level === "URGENT") return { stats, groups };
  const snapshot = a.tracking === "skip" ? null : a.snapshot;
  let source = "";
  if (snapshot && snapshot !== "0") {
    const [starts, , count, min, max, median, , last] = snapshot.split(",");
    source =
      a.tracking === "partial"
        ? "Incomplete tracker history"
        : "Tracker at assessment";
    stats.push(["Logged starts", starts]);
    if (+count > 0) stats.push(["Last interval", last + " days"]);
    if (+count > 1)
      stats.push(
        ["Median", Number(median) + " days"],
        ["Range", min === max ? min + " days" : min + "–" + max + " days"],
      );
    if (!+count)
      source += " · Two consecutive starts are needed to calculate length";
    else if (+count < +starts - 1)
      source += " · Unconfirmed intervals excluded";
  } else if (a.length || a.frequency) {
    source = "From your answers";
    if (a.length) stats.push(["Usual cycle", displayValue(a.length)]);
    if (a.frequency)
      stats.push(["Periods in 12 months", displayValue(a.frequency)]);
  }
  const cycle = [];
  if (a.cycle)
    cycle.push(
      a.cycle === "unknown"
        ? "Timing uncertain"
        : displayValue(a.cycle) + " timing",
    );
  if (snapshot && a.length) cycle.push(displayValue(a.length));
  if (snapshot && a.frequency)
    cycle.push(
      a.frequency === "unknown"
        ? "Annual count uncertain"
        : displayValue(a.frequency) + " periods in 12 months",
    );
  if (a.gap90 === "yes") cycle.push("Gap over 90 days");
  if (a.changed === "yes") cycle.push("Recent timing change");
  if (cycle.length) groups.push(["Menstrual history", cycle]);
  const physical = symptoms
    .filter(([k]) => a[k] === "yes")
    .map(([, label]) => label);
  if (a.rapid === "yes") physical.push("Rapid hair changes");
  if (symptoms.some(([k]) => a[k] !== undefined)) {
    if (symptoms.some(([k]) => a[k] === "unknown" || a[k] === undefined))
      physical.push("Some answers uncertain");
    if (!physical.length) physical.push("No listed physical symptoms reported");
    groups.push(["Physical symptoms", physical]);
  }
  if (a.family)
    groups.push([
      "Family history",
      [
        a.family === "yes"
          ? "PCOS in a parent or sibling"
          : a.family === "no"
            ? "No PCOS reported in a parent or sibling"
            : "Family history uncertain",
      ],
    ]);
  return { stats, source, groups };
}
