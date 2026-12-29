import test from "node:test";
import assert from "node:assert/strict";
import { cycleProblem, cyclePayload } from "../src/utils/cycleForm.js";

test("unknown dates and length are allowed",()=>{
  assert.equal(cycleProblem({lastPeriodDate:""}),"");
  assert.equal(cyclePayload({}).cycleMinDays,null);
});

test("only completed optional entries are sent",()=>{
  const form={lastPeriodDate:"2026-12-01",previousStarts:["2026-11-03",""],series:"yes"};
  assert.equal(cycleProblem(form),"");
  assert.deepEqual(cyclePayload(form).previousStarts,["2026-11-03"]);
  assert.equal(cyclePayload({...form,series:"no"}).consecutive,false);
  assert.ok(cycleProblem({...form,series:""}));
});

test("duplicates, reversed dates and incomplete ranges are rejected",()=>{
  for (const start of ["2026-12-01","2026-12-02"]) {
    assert.ok(cycleProblem({lastPeriodDate:"2026-12-01",previousStarts:[start],series:"yes"}));
  }
  assert.ok(cycleProblem({cycleMinDays:"30"}));
  assert.ok(cycleProblem({cycleMinDays:"40",cycleMaxDays:"22"}));
  assert.equal(cycleProblem({cycleMinDays:"40",cycleMaxDays:"60"}),"");
});

import {cycleDisplay, afterWindow} from "../src/utils/cycleDisplay.js";
test("short length needs an explicit confirmation",()=>{
  assert.ok(cycleProblem({averageCycleLength:"5"}));
  assert.equal(cycleProblem({averageCycleLength:"5",confirmedLength:true}),"");
  assert.equal(cycleProblem({periodDuration:"5"}),"");
});
test("dashboard explains sparse history without claiming ovulation",()=>{
  const s={recordedIntervals:[],pattern:"Learning"};
  assert.equal(cycleDisplay(s).value,"Ready to start");
  s.cycleDay=22;
  assert.equal(cycleDisplay(s).value,"Day 22");
  s.recordedIntervals=[28];
  s.cycleLength=28;
  assert.equal(cycleDisplay(s).value,"Day 22 of ~28");
  assert.match(cycleDisplay(s).detail,/2 more consecutive starts/);
  s.recordedIntervals=[28,28,28];
  assert.match(cycleDisplay(s).detail,/bleeding duration/);
  assert.equal(cycleDisplay({...s,phase:"Luteal",phaseEstimateAvailable:true}).value,"Luteal");
  assert.equal(afterWindow(1),"1 day past estimate");
});
