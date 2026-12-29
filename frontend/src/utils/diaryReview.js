const day = 86400000;
export function diaryReview(entries, cycle) {
  const days = new Map();
  for (const entry of entries) {
    if (!entry.symptoms?.length) continue;
    const set = days.get(entry.entryDate) || new Set();
    entry.symptoms.forEach((name) => set.add(name));
    days.set(entry.entryDate, set);
  }
  const summarize = (subset) => {
    let clear = 0;
    const counts = new Map();
    for (const [, symptoms] of subset) {
      if (symptoms.size === 1 && symptoms.has("Symptom-free")) clear++;
      for (const name of symptoms)
        if (name !== "Symptom-free")
          counts.set(name, (counts.get(name) || 0) + 1);
    }
    return {
      logged: subset.length,
      clear,
      counts: [...counts].sort((a, b) => b[1] - a[1]),
    };
  };
  const starts = (cycle?.events || []).filter(
    (e) => e.bleedingType === "PERIOD",
  );
  const completed = [];
  for (let i = 0; i + 1 < starts.length && completed.length < 2; i++) {
    if (starts[i].consecutive === false) break;
    const end = starts[i].startDate,
      start = starts[i + 1].startDate;
    const interval = [...days].filter(([d]) => d >= start && d < end);
    const length = (Date.parse(end) - Date.parse(start)) / day;
    const before = interval.filter(
      ([d]) => Date.parse(end) - Date.parse(d) <= 14 * day,
    );
    completed.push({
      start,
      length,
      ...summarize(interval),
      before: summarize(before),
    });
  }
  return { ...summarize([...days]), completed };
}
