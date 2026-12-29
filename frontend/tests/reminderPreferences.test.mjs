import test from "node:test";
import assert from "node:assert/strict";
import { alertOptions, cleanPreferences, reminderProblem } from "../src/utils/reminderPreferences.js";

test("extras cannot activate reminders on their own", () => {
  const preferences = ["PRELIMINARY", "CALENDAR"];
  assert.deepEqual(cleanPreferences(preferences), []);
  assert.ok(reminderProblem({ enabled:true, consent:true, preferences }));
  assert.deepEqual(alertOptions(["CHECKIN"]), { upcoming:false, dateAlerts:false });
});

test("clearing the last parent also clears dependent choices", () => {
  const all = ["UPCOMING","WINDOW","PRELIMINARY","CALENDAR","CHANGE"];
  assert.deepEqual(cleanPreferences(all),all);
  const openingOnly = cleanPreferences(all.slice(1));
  assert.deepEqual(openingOnly,["WINDOW","PRELIMINARY","CHANGE"]);
  assert.deepEqual(cleanPreferences(openingOnly.slice(1)),["CHANGE"]);
  assert.deepEqual(cleanPreferences(["UPCOMING","PRELIMINARY"]),["UPCOMING","PRELIMINARY"]);
});

test("consent required for enabling but not for opting out", () => {
  const form = {enabled:true, preferences:["CHECKIN"], consent:false};
  assert.ok(reminderProblem(form));
  assert.equal(reminderProblem({...form,consent:true}),"");
  assert.equal(reminderProblem({...form,enabled:false}),"");
});

import { dateNotice } from "../src/utils/reminderPreferences.js";

test("a preliminary date needs an explicit choice and shows the actual next run",()=>{
  const form={enabled:true, preferences:["UPCOMING"],daysBefore:2,
    plan:{preliminary:true,slots:[{lead:2,state:"READY",time:"22 Dec 2026, 11:00 AM IST"}]}};
  assert.match(dateNotice(form).text,/No date alert/);
  assert.equal(dateNotice(form).slot,undefined);
  form.preferences.push("PRELIMINARY");
  assert.match(dateNotice(form).text,/11:00 AM IST/);
  form.plan.slots[0].state="SENT";
  assert.match(dateNotice(form).text,/Already sent/);
  form.enabled=false;
  assert.equal(dateNotice(form),null);
});

test("missed advance reminder can still show an enabled opening reminder",()=>{
  const form={enabled:true,preferences:["UPCOMING"],daysBefore:2,plan:{slots:[
    {lead:0,state:"READY",time:"24 Dec 2026, 9:00 AM IST"},{lead:2,state:"MISSED"}]}};
  assert.match(dateNotice(form).text,/passed/);
  form.preferences.push("WINDOW");
  assert.equal(dateNotice(form).slot.lead,0);
});
