export function needsLengthCheck(form) {
  return Number(form.averageCycleLength)>0 && Number(form.averageCycleLength)<15;
}

export function cycleProblem(form) {
  const dates = [form.lastPeriodDate,...(form.previousStarts || [])].filter(Boolean);
  if (dates.some((date,i)=>i && date>=dates[i-1])) return "Enter consecutive dates from newest to oldest without duplicates.";
  if (dates.length>1 && !form.series) return "Please confirm whether the starts were consecutive.";
  if (Boolean(form.cycleMinDays)!==Boolean(form.cycleMaxDays) || Number(form.cycleMinDays)>Number(form.cycleMaxDays))
    return "Enter both ends of your cycle range, shortest first.";
  for (const key of ["cycleMinDays","cycleMaxDays","averageCycleLength","periodDuration"]) {
    const n=Number(form[key]);
    if (form[key] && (!Number.isInteger(n) || n<1 || n>(key==="periodDuration"?100:365)))
      return "Check the number of days or leave it blank.";
  }
  if (needsLengthCheck(form) && !form.confirmedLength)
    return "Please confirm the short cycle length or move it to bleeding duration.";
  return "";
}

export function cyclePayload(form) {
  return {
    previousStarts:(form.previousStarts || []).filter(Boolean),
    consecutive:form.series!=="no",
    cycleMinDays:Number(form.cycleMinDays)||null,
    cycleMaxDays:Number(form.cycleMaxDays)||null,
    cycleContext:form.cycleContext || "",
    predictionPaused:Boolean(form.predictionPaused)
  };
}
