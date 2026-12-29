const days = (later, earlier) =>
  (Date.parse(later) - Date.parse(earlier)) / 86400000;
const median = (values) => {
  const sorted = [...values].sort((a, b) => a - b);
  const n = sorted.length;
  return (sorted[Math.floor((n - 1) / 2)] + sorted[Math.floor(n / 2)]) / 2;
};

export function possibleMissing(events, entry, date) {
  if (!date || entry.bleedingType !== "PERIOD") return null;
  const prior = (events || [])
    .filter(
      (x) =>
        x.id !== entry.id && x.bleedingType === "PERIOD" && x.startDate < date,
    )
    .sort((a, b) => b.startDate.localeCompare(a.startDate));
  const gaps = [];
  for (
    let i = 0;
    i + 1 < prior.length && i < 6 && prior[i].consecutive !== false;
    i++
  )
    gaps.push(days(prior[i].startDate, prior[i + 1].startDate));
  if (gaps.length < 3 || Math.max(...gaps) - Math.min(...gaps) > 7) return null;
  const typical = median(gaps),
    gap = days(date, prior[0].startDate);
  if (
    typical < 15 ||
    typical >= 90 ||
    Math.abs(gap - 2 * typical) > Math.max(3, typical * 0.15)
  )
    return null;
  return { typical, gap };
}

export function timingNote(s) {
  if (s.dialMode === "PAUSED" || s.lastPeriodStale) return null;
  if (s.predictionStatus === "VARIABLE_CYCLES") {
    return "Your cycles vary too much for Femora to reliably estimate when your next period will start.";
  }
  if (s.predictionStatus === "RANGE_ONLY" && s.confidence === "Variable") {
    return "Your cycle lengths vary, so Femora can only suggest a possible range of dates.";
  }
  return null;
}

export const trackingTip = "Log the first day of each period. Over time, these dates may help Femora spot a pattern.";

export function describeHistory(s) {
  const values = s.recordedIntervals || [];
  if (!values.length) return null;
  const min = Math.min(...values),
    max = Math.max(...values);
  const teen = s.age > 0 && s.age < 18;
  const short = min < (teen ? 21 : 24),
    long = max > (teen ? 45 : 38);
  const limit = s.age >= 26 && s.age <= 41 ? 7 : 9;
  return {
    min,
    max,
    median: median(values),
    consistency:
      values.length < 3
        ? "Learning"
        : max - min > limit
          ? "Variable"
          : "Consistent",
    timing:
      short && long
        ? "Short and long"
        : short
          ? "Short intervals"
          : long
            ? "Long intervals"
            : "Within reference range",
  };
}

// The flag belongs to the later start. Only that pair is excluded from history.
export function periodRows(events = []) {
  const periods = events.filter(e => e.bleedingType === "PERIOD")
    .sort((a,b) => b.startDate.localeCompare(a.startDate));
  return periods.map((event, i) => {
    const date = event.startDate;
    const previous = periods[i + 1]?.startDate;
    const incomplete = event.consecutive === false;
    return { event, date, previous, incomplete,
      gap: previous && !incomplete ? days(date, previous) : null };
  });
}

// A newly inserted period changes the left boundary of just one flagged pair.
export function gapAfterInsert(before, after, date) {
  const previousGap = periodRows(before).find(row => row.incomplete &&
    row.date > date && (!row.previous || row.previous < date));
  if (!previousGap) return null;
  return periodRows(after).find(row => row.incomplete &&
    row.event.id === previousGap.event.id && row.previous === date) || null;
}
