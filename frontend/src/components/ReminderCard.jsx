import "./adaptiveCycle.css";
import { alertOptions, cleanPreferences, reminderProblem, dateNotice } from "../utils/reminderPreferences.js";
import { useEffect, useState } from "react";
import { Bell, CalendarPlus, Download, Send } from "lucide-react";

import { apiFetch, API_BASE } from "../api/http.js";

const EMPTY = { enabled:false, consent:false, preferences:[], daysBefore:2, status:"Off" };
const ROW = {
  display: "flex",
  gap: 12,
  flexWrap: "wrap",
  marginTop: 16,
};

function fromServer(data) {
  return { ...EMPTY, ...data, preferences: cleanPreferences(data.preferences ?? []) };
}

// Date -> 20261111
function compactDate(date) {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, "0");
  const day = String(date.getDate()).padStart(2, "0");

  return `${year}${month}${day}`;
}

// Reminder settings card for the Settings page (email + calendar):
//   <ReminderCard user={user} onToast={onToast} />
function ReminderCard({ user, onToast, onSaved }) {
  const [form, setForm] = useState(EMPTY);
  const [saved, setSaved] = useState(null);
  const { upcoming, dateAlerts } = alertOptions(form.preferences);
  const [estimateChoice,setEstimateChoice] = useState("");
  const plan = form.plan;
  const preliminary = plan?.preliminary;
  const needsChoice = form.enabled && dateAlerts && preliminary && !estimateChoice;
  const problem = needsChoice ? "Choose whether to use this preliminary estimate or wait." : reminderProblem(form);
  const notice = dateNotice(form);
  const estimateDate = plan?.windowStart && new Date(plan.windowStart+"T00:00:00").toLocaleDateString("en-GB",
    {day:"numeric",month:"short",year:"numeric"});
  const dirty = saved && (saved.enabled !== form.enabled || saved.consent !== form.consent
    || saved.daysBefore !== form.daysBefore || saved.preferences.length !== form.preferences.length
    || saved.preferences.some(key => !form.preferences.includes(key)));

  function acceptSettings(data) {
    const next = fromServer(data);
    setEstimateChoice(next.preferences.includes("PRELIMINARY") ? "include" :
      next.enabled && alertOptions(next.preferences).dateAlerts ? "wait" : "");
    setSaved(next);
    setForm(next);
  }
  const [loading, setLoading] = useState(Boolean(user?.userId));
  const [busy, setBusy] = useState("");
  const [error, setError] = useState("");

  useEffect(() => {
    if (!user?.userId) return undefined;

    let cancelled = false;

    async function load() {
      try {
        const response = await apiFetch(
          `${API_BASE}/api/reminders?userId=${encodeURIComponent(user.userId)}`
        );
        const data = await response.json().catch(() => ({}));

        if (!response.ok) throw new Error("Reminder settings are unavailable.");
        if (!cancelled && response.ok) {
          acceptSettings(data);
        }
      } catch {
        if (!cancelled) setError("Unable to load reminder settings. Please reload.");
      } finally {
        if (!cancelled) setLoading(false);
      }
    }

    load();
    // Keep the schedule current without overwriting unsaved selections.
    const refresh = setInterval(async () => {
      try {
        const response = await apiFetch(API_BASE+"/api/reminders");
        if (!response.ok) return;
        const {status,plan} = await response.json();
        if (!cancelled) setForm(current=>({...current,status,plan}));
      } catch { /* Retain the last known plan until the next refresh. */ }
    },60000);

    return () => {
      clearInterval(refresh);
      cancelled = true;
    };
  }, [user?.userId]);

  function update(fields) {
    if (fields.preferences && !alertOptions(fields.preferences).dateAlerts) setEstimateChoice("");
    setForm(current => ({ ...current, ...fields }));
    setError("");
  }

  function chooseEstimate(choice) {
    setEstimateChoice(choice);
    const preferences=form.preferences.filter(v=>v!=="PRELIMINARY");
    if (choice==="include") preferences.push("PRELIMINARY");
    update({preferences});
  }

  function option(key, label) {
    return <label className="cy-check">
      <input type="checkbox" checked={form.preferences.includes(key)}
        onChange={event => update({preferences: cleanPreferences(event.target.checked
          ? [...form.preferences, key] : form.preferences.filter(value => value !== key))})}/>
      {label}
    </label>;
  }

  async function save(event) {
    event.preventDefault();
    if (problem || !saved || busy) return;
    setBusy("save");
    setError("");

    try {
      const response = await apiFetch(`${API_BASE}/api/reminders`, {
        method: "PUT",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          userId: user.userId,
          channel: "EMAIL",
          phoneNumber: "",
          enabled: form.enabled,
          consent: form.enabled && form.consent,
          preferences: form.preferences,
          daysBefore: form.daysBefore,
        }),
      });

      const data = await response.json().catch(() => ({}));

      if (!response.ok) {
        throw new Error(
          data.message || "Could not save your reminder settings."
        );
      }

      acceptSettings(data);

      onToast?.({
        tone: "good",
        title: "Reminder settings saved",
        message: data.status,
      });
      onSaved?.(data);
    } catch (err) {
      setError(
        err instanceof TypeError
          ? "Cannot reach the server. Check that the backend is running."
          : err.message
      );
    } finally {
      setBusy("");
    }
  }

  async function sendTest() {
    setBusy("test");
    setError("");

    try {
      const response = await apiFetch(
        `${API_BASE}/api/reminders/test?userId=${encodeURIComponent(
          user.userId
        )}`,
        { method: "POST" }
      );

      const data = await response.json().catch(() => ({}));

      if (!response.ok) {
        throw new Error(data.message || "Could not send the test reminder.");
      }

      onToast?.({
        tone: "good",
        title: "Test reminder sent",
        message: "Check your inbox and spam folder for the delivery test. Scheduled reminders are separate.",
      });
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy("");
    }
  }

  // One tap: opens Google Calendar with the reminder already filled in. No file needed.
  async function addToGoogleCalendar() {
    setBusy("google");
    setError("");

    // Open the tab right away (inside the click) so browsers do not block it.
    const tab = window.open("about:blank", "_blank");

    try {
      const response = await apiFetch(
        `${API_BASE}/api/cycle/summary?userId=${encodeURIComponent(
          user.userId
        )}`
      );
      const data = await response.json().catch(() => ({}));

      if (!response.ok || !data.nextPeriodDate || data.lastPeriodStale || data.predictionStatus !== "HISTORICAL_ESTIMATE" || !data.windowStart || data.windowStart<new Date().toLocaleDateString("sv-SE",{timeZone:"Asia/Kolkata"})) {
        throw new Error(
          data.message ||
            "Calendar reminders need a future estimate based on consistent recorded intervals. Keep logging actual period dates."
        );
      }

      const [year, month, day] = data.windowStart.split("-").map(Number);
      const period = new Date(year, month - 1, day);

      const today = new Date();
      today.setHours(0, 0, 0, 0);

      // Remind 2 days before, or on the day itself if that moment has already passed.
      let remindOn = new Date(period);
      remindOn.setDate(remindOn.getDate() - form.daysBefore);
      if (remindOn < today) remindOn = period;

      const stamp = compactDate(remindOn);
      const nice = period.toLocaleDateString(undefined, {
        weekday: "short",
        day: "numeric",
        month: "short",
      });

      const params = new URLSearchParams({
        action: "TEMPLATE",
        text: "Femora reminder",
        dates: `${stamp}T090000/${stamp}T091500`,
        details: `Your estimated window begins around ${nice}. This is an estimate. Log your period in Femora to keep your predictions up to date.`,
      });

      const url = `https://calendar.google.com/calendar/render?${params.toString()}`;

      if (tab) {
        tab.location.href = url;
      } else {
        window.location.href = url;
      }
    } catch (err) {
      if (tab) tab.close();

      setError(
        err instanceof TypeError
          ? "Cannot reach the server. Check that the backend is running."
          : err.message
      );
    } finally {
      setBusy("");
    }
  }

  // Fallback for Apple Calendar and Outlook: downloads a .ics file.
  async function downloadCalendarFile() {
    setBusy("file");
    setError("");

    try {
      const response = await apiFetch(
        `${API_BASE}/api/reminders/calendar?userId=${encodeURIComponent(
          user.userId
        )}`
      );

      if (!response.ok) {
        const data = await response.json().catch(() => ({}));
        throw new Error(
          data.message || "Could not create your calendar file."
        );
      }

      const blob = await response.blob();
      const url = URL.createObjectURL(
        new Blob([blob], { type: "text/calendar" })
      );

      const link = document.createElement("a");
      link.href = url;
      link.download = "femora-reminders.ics";
      document.body.appendChild(link);
      link.click();
      link.remove();

      window.setTimeout(() => URL.revokeObjectURL(url), 1000);

      onToast?.({
        tone: "good",
        title: "Calendar file ready",
        message: "Open the downloaded file to add your reminders.",
      });
    } catch (err) {
      setError(
        err instanceof TypeError
          ? "Cannot reach the server. Check that the backend is running."
          : err.message
      );
    } finally {
      setBusy("");
    }
  }

  return (
    <section className="set-card cy cy-email" aria-labelledby="set-remind-title">
      <div className="set-card-head">
        <span className="set-card-icon">
          <Bell size={18} aria-hidden="true" />
        </span>

        <div>
          <h2 id="set-remind-title">Period reminders</h2>
          {saved && <p role="status">
            {dirty ? (form.enabled ? "Unsaved changes" : "Save to turn reminders off") : form.status}
          </p>}
        </div>
      </div>

      {loading ? (
        <p className="set-state" role="status">
          Loading your reminder settings...
        </p>
      ) : saved && (
        <form onSubmit={save} noValidate>
          <fieldset className="cy-email-options" disabled={Boolean(busy)}>
          <label className="set-check">
            <input
              type="checkbox"
              checked={form.enabled}
              onChange={event => update({enabled:event.target.checked})}
            />
            <span>Enable email reminders{user?.email ? " for "+user.email.slice(0,1)+"•••@"+user.email.split("@").at(-1) : ""}</span>
          </label>

          {form.enabled && <div className="cy-fields">
            <div className="cy-email-group">
              {preliminary && <div className="cy-estimate-note">
                <strong>Preliminary estimate · {estimateDate}</strong>
                <p>{dateAlerts && estimateChoice==="include" ? "Your date alerts include early estimates." : "To get an email for this date, choose a date alert and select “Use preliminary estimates”."}</p>
              </div>}
              {option("UPCOMING","Before my estimated period")}
              {upcoming && <div className="cy-email-extra">
                <label>How far in advance?
                  <select value={form.daysBefore} onChange={e=>update({daysBefore:Number(e.target.value)})}>
                    {[1,2,3,4,5,6,7].map(n=><option key={n} value={n}>{n} {n===1?"day":"days"} before</option>)}
                  </select>
                </label>
                {option("CALENDAR","Attach a calendar file when a date is available")}
              </div>}
              {option("WINDOW","On the first day of my estimated window")}
              {dateAlerts && <fieldset className="cy-estimate-pick">
                <legend>{preliminary ? "Should we use this estimate?" : "Which estimates should trigger emails?"}</legend>
                <label className="cy-check">
                  <input type="radio" name="estimatePolicy" checked={estimateChoice==="include"}
                    onChange={()=>chooseEstimate("include")}/>
                  <span>Use preliminary estimates{preliminary ? " · "+estimateDate : ""}
                    <small>Include early estimates as well as those based on longer history.</small></span>
                </label>
                <label className="cy-check">
                  <input type="radio" name="estimatePolicy" checked={estimateChoice==="wait" || (!preliminary && !estimateChoice)}
                    onChange={()=>chooseEstimate("wait")}/>
                  <span>Use established estimates only
                    <small>{preliminary ? "Skip this estimate and wait until enough consistent starts are logged." : "Wait for enough recorded cycles before sending date alerts."}</small></span>
                </label>
              </fieldset>}
              {notice && <div className="cy-schedule" aria-live="polite">
                <strong>{needsChoice ? "Choose an estimate option to see your schedule." :
                  (dirty && notice.slot ? "After saving · " : "")+notice.text}</strong>
                {notice.slot && <>
                  <small>Planned send time if your dates stay the same and Femora is running.</small>
                  <details>
                    <summary>Preview period reminder</summary>
                    <strong>A gentle reminder from Femora</strong>
                    <p>{notice.slot.message}</p>
                    {notice.slot.lead>0 && plan.calendarAvailable && form.preferences.includes("CALENDAR") &&
                      <small>Includes a calendar attachment (.ics)</small>}
                    <small>Preview only. No email was sent.</small>
                  </details>
                </>}
              </div>}
            </div>
            {option("CHECKIN","Tracking check-ins, missed logs and follow-ups")}
            {option("CHANGE","When my recorded pattern changes")}
            <label className="cy-check cy-consent"><input type="checkbox" checked={form.consent}
              onChange={event=>update({consent:event.target.checked})}/>
              I agree to the selected emails. I can turn them off in Settings.</label>
          </div>}
          {problem && <small id="reminder-guidance" role="status">{problem}</small>}
          </fieldset>

          {!onSaved && <small className="cy-test-note">A delivery test sends a sample email immediately. It won’t trigger your period reminder.</small>}
          <div style={ROW}>
            {!onSaved && <button
              type="button"
              className="set-btn set-btn-ghost"
              onClick={sendTest}
              disabled={busy !== ""}
            >
              <Send size={15} aria-hidden="true" />{" "}
              {busy === "test" ? "Sending..." : "Test email delivery"}
            </button>}

            <button
              type="submit"
              className="set-btn set-btn-primary"
              aria-describedby={problem ? "reminder-guidance" : undefined}
              disabled={busy !== "" || Boolean(problem)}
            >
              {busy === "save" ? "Saving..." : "Save reminders"}
            </button>
          </div>
        </form>
      )}

      {!onSaved && <div style={{ marginTop: 24 }}>
        <h3>Add to your calendar</h3>

        <p>
          Calendar downloads need an estimate from recorded cycles. Imported events do not update automatically.
        </p>

        <div style={ROW}>
          <button
            type="button"
            className="set-btn set-btn-primary"
            onClick={addToGoogleCalendar}
            disabled={busy !== ""}
          >
            <CalendarPlus size={16} aria-hidden="true" />{" "}
            {busy === "google" ? "Opening..." : "Add to Google Calendar"}
          </button>

          <button
            type="button"
            className="set-btn set-btn-ghost"
            onClick={downloadCalendarFile}
            disabled={busy !== ""}
          >
            <Download size={15} aria-hidden="true" />{" "}
            {busy === "file" ? "Preparing..." : "Apple / Outlook file"}
          </button>
        </div>

      </div>}
      {error && <small className="set-error" role="alert">{error}</small>}
    </section>
  );
}

export default ReminderCard;