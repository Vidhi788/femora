import { periodRows, describeHistory, timingNote, trackingTip } from "../utils/cyclePatterns.js";
import "./cyclePatterns.css";

const date = (value) =>
  new Date(value + "T12:00:00").toLocaleDateString("en-GB", {
    day: "numeric",
    month: "short",
    year: "2-digit",
  });
function Trend({ title, items, empty }) {
  const step = Math.ceil(Math.max(1, ...items.map(x => x.value)) / 4);
  return (
    <section className="cp-plot" aria-label={title}>
      <h3>{title}</h3>
      {!items.length ? <p>{empty}</p> : (
        <>
          <small>Days · Last {items.length} {items.length === 1 ? "entry" : "entries"}</small>
          <div className="cp-graph">
            {[0,1,2,3,4].map(n => (
              <span key={n} className="cp-gridline" style={{bottom: n * 25 + "%"}} aria-hidden="true">
                <span>{n * step}</span>
              </span>
            ))}
            {items.slice().reverse().map(({when,value}) => (
              <div key={when} className="cp-column" title={date(when) + " · " + value + " days"}>
                <span className="cp-date">{date(when).slice(0,-3)}<br/>{when.slice(0,4)}</span>
                <div className="cp-bar" style={{height: 100 * value / (step * 4) + "%"}}>
                  <b>{value}d</b>
                </div>
              </div>
            ))}
          </div>
        </>
      )}
    </section>
  );
}
export default function CyclePatterns({ summary: s }) {
  if (!s?.lastPeriodDate) return null;
  const note = timingNote(s);
  const stats = describeHistory(s),
    h = s.forecastHistory;
  const rows = periodRows(s.events);
  const intervals = rows.filter(row => row.gap !== null).slice(0, 6)
    .map(row => ({ when: row.date, value: row.gap }));
  const hasGap = rows.some(row => row.incomplete);
  const durations = (s.events || [])
    .filter((e) => e.bleedingType === "PERIOD" && e.endDate)
    .slice(0, 6)
    .map((e) => ({
      when: e.startDate,
      value: 1 + (Date.parse(e.endDate) - Date.parse(e.startDate)) / 86400000,
    }));
  const metrics = stats
    ? [
        ["Typical interval", stats.median + " days"],
        ["Recorded range", stats.min + "–" + stats.max + " days"],
        ["Consistency", stats.consistency],
        ["Timing", stats.timing],
      ]
    : [];
  return (
    <section
      className="dash-section cp-section"
      aria-label="Your cycle patterns"
    >
      <div className="dash-section-head">
        <h2>Your cycle patterns</h2>
      </div>
      <article className="dash-card cp-card">
        {stats ? (
          <>
            <div className="cp-metrics">
              {metrics.map(([label, value]) => (
                <div key={label}>
                  <small>{label}</small>
                  <strong>{value}</strong>
                </div>
              ))}
            </div>
            <p>
              Based on {s.recordedIntervals.length} consecutive{" "}
              {s.recordedIntervals.length === 1 ? "interval" : "intervals"}. The
              recorded range describes your past cycles.
            </p>
          </>
        ) : null}
        {s.timingChange && (
          <aside className="cp-timing-note">
            <strong>Why your estimate is on hold</strong>
            <p>{s.timingChange}</p>
          </aside>
        )}
        {note && (
          <aside className="cp-timing-note">
            <strong>{s.windowStart ? "Why we show a range" : "Why there's no estimate yet"}</strong>
            <p>{note} {trackingTip}</p>
          </aside>
        )}
        <div className="cp-charts">
          <Trend title="Days between starts" items={intervals} empty={hasGap ? "Intervals with a possible missing period are excluded." : "Log two consecutive period starts to see your first interval."} />
          <Trend title="Bleeding duration" items={durations} empty="Save a period end date to see bleeding duration." />
        </div>
        <details>
          <summary>How Femora estimates timing</summary>
          <p>{s.healthInsight}</p>
          {s.predictionStatus === "HISTORICAL_ESTIMATE" && (
            <p>
              We give recent intervals more weight and check for a lasting shift
              in timing. {s.windowBasis}
            </p>
          )}
          {s.predictionStatus === "RANGE_ONLY" && (
            <p>
              We show the bounds of your reported or recent intervals because a
              single day would be uncertain.
            </p>
          )}
          <p>
            A cycle can be predictable and still be long or short. Calendar
            phases cannot confirm ovulation.
          </p>
        </details>
        <h3>Past predictions</h3>
        {h?.windows > 0 ? (
          <p>
            <strong>
              {h.hits} of {h.windows}
            </strong>{" "}
            starts inside the estimated window · Average window{" "}
            {h.meanWidth.toFixed(1)} days
            {h.points > 0 && (
              <>
                {" "}
                · Average error {h.meanError.toFixed(1)} days across {h.points}{" "}
                single-date estimates
              </>
            )}
          </p>
        ) : (
          <p>
            Accuracy appears after a saved estimate is followed by a confirmed
            start.
          </p>
        )}
        {!!h?.recent?.length && (
          <details>
            <summary>Compare estimates with logged dates</summary>
            <p>
              {h.skipped} without a usable prediction · {h.missing} incomplete
              intervals excluded. Showing up to 12 recent comparisons.
            </p>
            {h.recent.map((r) => (
              <div key={r.start} className="cp-compare">
                <span>
                  {!r.complete
                    ? "Incomplete history"
                    : !r.from
                      ? "No forecast"
                      : r.from === r.to
                        ? date(r.from)
                        : date(r.from) + " – " + date(r.to)}
                  {r.predicted && r.from !== r.to && (
                    <small> Central estimate {date(r.predicted)}</small>
                  )}
                </span>
                <span>Logged {date(r.actual)}</span>
              </div>
            ))}
          </details>
        )}
      </article>
    </section>
  );
}
