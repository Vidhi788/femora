import { timingNote, trackingTip } from "./cyclePatterns.js";

// A cycle day is observable from a recorded start. A phase is an illustration.
export function cycleDisplay(s) {
  const day = s.cycleDay;
  const length = s.cycleLength;
  const count = s.recordedIntervals.length;
  const progress = day ? "Day " + day : "Add a start date";
  const result = (label, value, title, detail) => ({label,value,title,detail});
  if (s.dialMode === "PAUSED")
    return result("Cycle tracking","Paused","Predictions paused","You can still record bleeding while reminders are paused.");
  if (s.bleedingRecorded)
    return result("Reported today","Bleeding logged","Bleeding recorded","Add the end date when bleeding stops.");
  if (s.phase==="Menstrual" && !s.phaseEstimateAvailable)
    return result("Estimated phase","Menstrual","Possible menstrual days",
      "Based on your usual bleeding duration. Add the end date if bleeding has stopped.");
  if (!day)
    return result("Cycle tracking","Ready to start","Your first entry","Log the first day of your most recent period.");
  if (s.lastPeriodStale && s.waitingToday)
    return result("Since last start",progress,"Checked in today","Log your period when it starts.");
  if (s.lastPeriodStale)
    return result("Since last start",progress,"Check your dates","Log your period if it started, or confirm that you’re still waiting.");
  if (s.phaseEstimateAvailable)
    return result("Estimated phase",s.phase==="Ovulation" ? "Possible ovulation" : s.phase,
      s.pattern,"Calendar illustration based on your recorded cycles. Ovulation is unconfirmed.");
  if (s.timingChange)
    return result("Since last start",progress,"Your cycle length changed","We’ll reassess timing when you log your next period.");
  if (s.predictionStatus==="REVIEW")
    return result("Since last start",progress,"Review your entries","Check for missed periods, spotting or an incorrect start date.");
  const note = timingNote(s);
  if (note)
    return result("Since last start", progress, "Your cycle timing varies", note + " " + trackingTip);
  if (!length)
    return result("Since last start",progress,s.windowStart ? "Possible timing" : "Tracking your cycle",
      s.windowStart || s.pattern.includes("Variable") ? "Timing varies. A specific phase would be uncertain." :
      "Add an earlier period start or your usual cycle length in Settings for an estimate.");
  const position = day<=length ? progress+" of ~"+length : progress;
  const title = s.confidence==="Preliminary" ? "Preliminary estimate" : s.pattern;
  if (s.pattern.includes("Short") || s.pattern.includes("Long") || s.patternChanged)
    return result("Cycle progress",position,title,"Your recorded timing makes phase dates uncertain.");
  if (count<3) {
    const missing=3-count;
    return result("Cycle progress",position,title,
      "Phase estimates need "+missing+" more consecutive "+(missing===1?"start":"starts")+
      (!s.periodDuration?" and your usual bleeding duration":"")+". Timing also needs to be consistent.");
  }
  return result("Cycle progress",position,title,!s.periodDuration ?
    "Add your bleeding duration in Settings or record an end date to help estimate phases." :
    "There isn’t enough information to identify a phase reliably right now.");
}

export function afterWindow(days) {
  return days===1 ? "1 day past estimate" : days+" days past estimate";
}
