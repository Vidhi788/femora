import { useEffect, useRef } from "react";

const date = iso => new Date(iso + "T12:00:00").toLocaleDateString("en-GB", {
  day: "numeric", month: "short", year: "numeric",
});

function spanOf(row) {
  return row.previous ? `between ${date(row.previous)} and ${date(row.date)}` : `before ${date(row.date)}`;
}

export function GapNotice({ gaps, paused, onReview, onAdd }) {
  if (!gaps.length) return null;
  return (
    <aside className="dash-card gap-panel" aria-label="Period history to review">
      <strong>{paused ? "Check a gap to update your prediction" : "Check your period history"}</strong>
      <p>We’ve left the flagged gaps out of your cycle lengths. Your other recorded intervals are still available.</p>
      {gaps.map(row => (
        <div className="gap-row" key={row.date}>
          <span>Possible missing period {spanOf(row)}</span>
          <div className="cp-actions">
            <button type="button" className="btn btn-ghost" onClick={() => onAdd(row)}>Add missing period</button>
            <button type="button" className="btn btn-primary" onClick={() => onReview(row)}>Review gap</button>
          </div>
        </div>
      ))}
    </aside>
  );
}

export function GapReview({ row, busy, error, onConfirm, onAdd, onLater }) {
  const dialog = useRef(null);
  useEffect(() => {
    const node = dialog.current;
    node.showModal();
    return () => node.close();
  }, []);
  return (
    <dialog ref={dialog} className="dash-card gap-panel gap-dialog" aria-labelledby="gap-heading"
      onCancel={e => { e.preventDefault(); if (!busy) onLater(); }}>
      <h2 id="gap-heading">{row.inserted ? "Period saved" : "Review this gap"}</h2>
      <p>Is your period history complete {spanOf(row)}?</p>
      <p>Confirm only if no other period started in this gap. If you’re unsure, you can review it later.</p>
      {error && <p role="alert">{error}</p>}
      <div className="cp-actions">
        <button type="button" className="btn btn-primary" disabled={busy} onClick={onConfirm}>
          {busy ? "Updating…" : "Yes, update predictions"}
        </button>
        <button type="button" className="btn btn-ghost" disabled={busy} onClick={() => onAdd(row)}>Add another missing period</button>
        <button type="button" className="btn btn-ghost" disabled={busy} onClick={onLater}>I’m not sure · Review later</button>
      </div>
    </dialog>
  );
}
