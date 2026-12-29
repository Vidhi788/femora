const types = ["UPCOMING", "WINDOW", "CHECKIN", "CHANGE"];

export function alertOptions(preferences) {
  const upcoming = preferences.includes("UPCOMING");
  return { upcoming, dateAlerts: upcoming || preferences.includes("WINDOW") };
}

export function cleanPreferences(preferences) {
  const { upcoming, dateAlerts } = alertOptions(preferences);
  return preferences.filter(key => types.includes(key)
    || (key === "PRELIMINARY" && dateAlerts)
    || (key === "CALENDAR" && upcoming));
}

export function reminderProblem({ enabled, preferences, consent }) {
  if (!enabled) return "";
  if (!preferences.some(key => types.includes(key))) return "Choose at least one reminder to continue.";
  if (!consent) return "Check the consent box to receive your selected emails.";
  return "";
}

export function dateNotice(form) {
  const {upcoming,dateAlerts} = alertOptions(form.preferences);
  if (!form.enabled || !dateAlerts || !form.plan) return null;
  const {plan, preferences, daysBefore} = form;
  if (!plan.slots?.length) return {text: plan.status==="Paused" ?
    "Predictions are paused. Resume tracking to receive date alerts." :
    "We’ll wait for a suitable cycle estimate before scheduling a date alert."};
  if (plan.preliminary && !preferences.includes("PRELIMINARY"))
    return {text:"No date alert for this estimate. Choose “Use preliminary estimates” to include it."};
  const selected = plan.slots.filter(s => s.lead===0 ? preferences.includes("WINDOW") : upcoming && s.lead===daysBefore);
  const advance = selected.find(s => s.lead>0);
  const slot = advance?.state==="READY" ? advance : selected.find(s=>s.state==="READY");
  const missed = advance?.state==="MISSED";
  if (slot) return {slot,text: (missed ? "The advance reminder time has passed. " : "")+
    (slot.lead ? "Advance reminder" : "Window opening reminder")+" · "+slot.time};
  const state = (advance || selected[0])?.state;
  const labels = {
    SENT: "Already sent for this cycle. Changing the timing won’t send it twice.",
    SENDING: "Your reminder is being sent.",
    FAILED: "Delivery failed. Check your email address and try a delivery test.",
    DISABLED: "The reminder scheduler is paused.",
    MISSED: "That reminder time has passed for this cycle. Try fewer days in advance or select the window opening alert."
  };
  return {text: labels[state] || "Waiting for an updated schedule."};
}
