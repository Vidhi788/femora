export function trackerRows(snapshot) {
  if (!snapshot || snapshot === "0") return [];
  const [starts, latest, count, min, max, median, mean, last] =
    snapshot.split(",");
  const rows = [
    ["Logged starts", starts],
    ["Last logged start", latest],
  ];
  if (!Number(count))
    return [...rows, ["Cycle length", "Needs two consecutive starts"]];
  rows.push(["Last interval", last + " days"]);
  if (Number(count) > 1)
    rows.push(
      ["Consecutive intervals", count],
      ["Shortest / longest", min + " / " + max + " days"],
      ["Median / average", median + " / " + mean + " days"],
      ["Difference", Number(max) - Number(min) + " days"],
    );
  if (Number(max) > 90) rows.push(["Long gap", "Over 90 days recorded"]);
  if (Number(count) < Number(starts) - 1)
    rows.push(["Missing logs", "Unconfirmed intervals excluded"]);
  return rows;
}
