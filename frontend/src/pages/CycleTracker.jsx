import { ArrowLeft, CalendarPlus } from "lucide-react";
import CyclePatterns from "../components/CyclePatterns.jsx";
import PeriodHistory from "./PeriodHistory.jsx";

export default function CycleTracker({ summary, gapNotice, userName, onBack, onLog, onEdit, banner, onRetry }) {
  return (
    <section className="cp-page" aria-labelledby="tracker-title">
      <button type="button" className="btn btn-ghost" onClick={onBack}>
        <ArrowLeft size={16} aria-hidden="true" /> Overview
      </button>
      <div className="cp-heading">
        <h1 id="tracker-title">Cycle tracker</h1>
        {summary && (
          <div className="cp-actions">
            {!!summary.events?.length && (
              <button type="button" className="btn btn-ghost"
                onClick={() => document.getElementById("dash-period-history")?.scrollIntoView({ block: "start" })}>
                View history
              </button>
            )}
            <button type="button" className="btn btn-primary" onClick={onLog}>
              <CalendarPlus size={17} aria-hidden="true" /> Log period
            </button>
          </div>
        )}
      </div>
      {banner.state === "error" ? (
        <div className="dash-banner is-error" role="alert">
          <p>{banner.message}</p>
          <button type="button" className="btn btn-soft" onClick={onRetry}>Retry</button>
        </div>
      ) : !summary && <p role="status">Loading your cycle history…</p>}
      {summary && (
        <>
          {gapNotice}
          {summary.lastPeriodDate ? (
            <CyclePatterns summary={summary} />
          ) : (
            <article className="dash-card">
              <h2>Start with your last period</h2>
              <p>Log a start and end date to see bleeding duration. Two consecutive starts show your first cycle length.</p>
            </article>
          )}
          <PeriodHistory summary={summary} userName={userName} onEdit={onEdit} />
        </>
      )}
    </section>
  );
}
