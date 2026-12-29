import test from "node:test";
import assert from "node:assert/strict";
import { reportSections, answerRows } from "../src/pages/pcosReport.js";
import { buildPdf } from "../src/pages/pcosReportPdf.js";

const report = {
  level: "STRONG_MATCH",
  answers:
    "v4;F;I;cycle=regular;length=veryLong;frequency=under8;hairGrowth=yes;family=yes;tracking=partial;snapshot=3,2026-12-22,2,59,60,59.5,59.5,60;research=above",
  findings: ["Long cycles"],
  nextSteps: ["Bring dates"],
};

test("a saved report groups symptoms, flags incomplete history and excludes model output", () => {
  const { stats, source, groups } = reportSections(report);
  assert.equal(stats.length, 4);
  assert.match(source, /Incomplete/);
  assert.equal(groups.length, 3);
  assert.equal(
    answerRows(report.answers).some((row) => row.includes("above")),
    false,
  );
});
test("one logged date never produces a length estimate", () => {
  const { stats, source } = reportSections({
    answers: "tracking=confirmed;snapshot=1,2026-12-22,0",
  });
  assert.deepEqual(stats, [["Logged starts", "1"]]);
  assert.match(source, /consecutive/);
});
test("skipped tracker uses self-reported length only", () => {
  const r = { answers: "length=long;tracking=skip;snapshot=1,2026-12-22,0" };
  assert.equal(reportSections(r).source, "From your answers");
  assert.equal(JSON.stringify(answerRows(r.answers)).includes("2026"), false);
});
test("legacy, urgent and complete reports export", () => {
  for (const r of [
    report,
    { level: "REVIEW", answers: "v3;cycle=regular" },
    { level: "URGENT", answers: "flags=chest" },
  ]) {
    const pdf = buildPdf(r);
    assert.ok(pdf.output().startsWith("%PDF"));
    assert.equal(pdf.getNumberOfPages(), r.level === "URGENT" ? 1 : 2);
  }
});
