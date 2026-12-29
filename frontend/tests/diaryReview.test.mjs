import test from "node:test";
import assert from "node:assert/strict";
import { diaryReview } from "../src/utils/diaryReview.js";
test("counts tagged dates once, keeps unknown dates out and respects incomplete cycles", () => {
  const events = ["2026-03-01", "2026-02-01", "2026-01-01"].map(
    (startDate, i) => ({
      startDate,
      bleedingType: "PERIOD",
      consecutive: i !== 1,
    }),
  );
  const entries = ["02", "15", "15", "25"].map((n, i) => ({
    entryDate: "2026-02-" + n,
    symptoms: [i === 0 ? "Symptom-free" : "Cramps"],
  }));
  const result = diaryReview(entries, { events });
  assert.equal(result.logged, 3);
  assert.equal(result.clear, 1);
  assert.equal(result.completed.length, 1);
  assert.deepEqual(result.completed[0].before.counts, [["Cramps", 2]]);
});
