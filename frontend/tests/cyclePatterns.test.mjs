import test from "node:test";
import assert from "node:assert/strict";
import {
  timingNote, periodRows, gapAfterInsert,
  possibleMissing,
  describeHistory,
} from "../src/utils/cyclePatterns.js";
import { cycleDisplay } from "../src/utils/cycleDisplay.js";

test("variable cycles explain a withheld estimate even when timing is long", () => {
  const s = { recordedIntervals: [25, 40, 30], cycleDay: 19, pattern: "Long intervals",
    predictionStatus: "VARIABLE_CYCLES" };
  assert.match(timingNote(s), /vary too much/);
  assert.match(cycleDisplay(s).detail, /first day of each period/);
  assert.equal(cycleDisplay(s).value, "Day 19");
  for (const predictionStatus of ["REVIEW", "PAUSED", "HISTORICAL_ESTIMATE", "INSUFFICIENT_HISTORY"])
    assert.equal(timingNote({ ...s, predictionStatus }), null);
  assert.match(timingNote({ predictionStatus: "RANGE_ONLY", confidence: "Variable" }), /possible range/);
  assert.equal(timingNote({ predictionStatus: "RANGE_ONLY", confidence: "Reported range" }), null);
});

const events = ["2026-04-01", "2026-03-04", "2026-02-04", "2026-01-07"].map(
  (startDate, id) => ({
    id,
    startDate,
    bleedingType: "PERIOD",
    consecutive: true,
  }),
);
const entry = { bleedingType: "PERIOD" };
test("double interval prompts without changing logs", () => {
  assert.deepEqual(possibleMissing(events, entry, "2026-05-27"), {
    gap: 56,
    typical: 28,
  });
  assert.equal(possibleMissing(events, entry, "2026-04-29"), null);
  assert.equal(
    possibleMissing(events, { bleedingType: "SPOTTING" }, "2026-05-27"),
    null,
  );
  assert.equal(possibleMissing(events.slice(1), entry, "2026-04-29"), null);
  assert.equal(
    possibleMissing(
      [{ ...events[0], consecutive: false }, ...events.slice(1)],
      entry,
      "2026-05-27",
    ),
    null,
  );
});
test("predictability and timing are independent", () => {
  const long = describeHistory({ age: 30, recordedIntervals: [60, 61, 59] });
  assert.equal(long.consistency, "Consistent");
  assert.equal(long.timing, "Long intervals");
  assert.equal(
    describeHistory({ age: 30, recordedIntervals: [18, 45, 30] }).consistency,
    "Variable",
  );
  assert.equal(describeHistory({ age: 30, recordedIntervals: [] }), null);
});

test("backfilling a period preserves earlier bars and prompts for the later start only", () => {
  const latest = { id: 7, startDate: "2026-05-27", bleedingType: "PERIOD", consecutive: false };
  const before = [latest, ...events];
  const added = { id: 8, startDate: "2026-04-29", bleedingType: "PERIOD" };
  const after = [added, ...before];
  const bars = data => periodRows(data).map(row => row.gap).filter(x => x !== null);
  assert.deepEqual(bars(before), [28,28,28]);
  assert.deepEqual(bars(after), [28,28,28,28]);
  const review = gapAfterInsert(before, after, added.startDate);
  assert.equal(review.event.id, latest.id);
  assert.equal(review.previous, added.startDate);
  assert.equal(latest.consecutive, false);
  assert.deepEqual(bars([{ ...latest, consecutive: true }, added, ...events]), [28,28,28,28,28]);
  assert.equal(gapAfterInsert(after, after, added.startDate), null);
  assert.equal(gapAfterInsert(before, [{...added,bleedingType:"SPOTTING"},...before], added.startDate), null);
  assert.equal(gapAfterInsert([{...latest,consecutive:true},...events], after, added.startDate), null);
});

test("only the gap immediately after a new start is reviewed", () => {
  const before = events.map(e => ({...e, consecutive: e.id > 1}));
  const added = { id: 10, startDate: "2026-02-18", bleedingType: "PERIOD" };
  const after = [...before, added];
  assert.equal(gapAfterInsert(before, after, added.startDate).event.id, 1);
  assert.equal(periodRows(after).filter(r => r.incomplete).length, 2);
  assert.equal(gapAfterInsert(before, after, "2026-06-01"), null);
});

test("check-in and changed timing avoid repeat missing-log prompts", () => {
  const s = { recordedIntervals: [28,28,28], cycleDay: 42, lastPeriodStale: true };
  assert.match(cycleDisplay(s).detail, /confirm/);
  const waiting = cycleDisplay({ ...s, waitingToday: true });
  assert.equal(waiting.value, "Day 42");
  assert.doesNotMatch(waiting.detail, /confirm/);
  const review = { recordedIntervals: [28,28,28,56], cycleDay: 6, predictionStatus: "REVIEW" };
  assert.match(cycleDisplay(review).detail, /missed/);
  assert.match(cycleDisplay({ ...review, timingChange: "Changed" }).title, /length changed/);
});
