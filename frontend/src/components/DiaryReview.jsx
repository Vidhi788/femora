import { useState } from "react";
import { apiFetch, API_BASE } from "../api/http.js";
import { diaryReview } from "../utils/diaryReview.js";

export default function DiaryReview({ kind, cycle }) {
  const [entries, setEntries] = useState(null);
  const [status, setStatus] = useState("");
  async function read() {
    setStatus("Loading…");
    try {
      const r = await apiFetch(API_BASE + "/api/journal?days=365");
      if (!r.ok) throw Error();
      const rows = await r.json();
      setEntries(
        rows.map(({ entryDate, symptoms }) => ({ entryDate, symptoms })),
      );
      setStatus("");
    } catch {
      setStatus("Unable to load diary. You can continue from memory.");
    }
  }
  const result = entries && diaryReview(entries, cycle);
  return (
    <details>
      <summary>Review your symptom diary (optional)</summary>
      <p>
        Review symptom tags from the past year before answering. Missing dates
        are unknown. This preview stays separate from the saved report.
      </p>
      {!result && (
        <button type="button" disabled={status === "Loading…"} onClick={read}>
          Show diary summary
        </button>
      )}
      {status && <p role="status">{status}</p>}
      {result && (
        <>
          <p>
            {result.logged} {result.logged===1?"day":"days"} with tags · {result.clear} marked symptom-free
          </p>
          <ul>
            {result.counts.map(([name, n]) => (
              <li key={name}>
                {name} · {n} {n === 1 ? "day" : "days"}
              </li>
            ))}
          </ul>
          {kind !== "menopause" &&
            result.completed.map((row) => (
              <div key={row.start} className="pv3-note">
                <strong>Cycle starting {row.start}</strong>
                <p>
                  {row.logged} of {row.length} days recorded · {row.clear}{" "}
                  symptom-free
                </p>
                {kind === "pms" && (
                  <p>
                    Final {Math.min(14, row.length)} days before the next start
                    · {row.before.logged} logged.{" "}
                    {row.before.counts
                      .map(([tag, n]) => tag + " (" + n + ")")
                      .join(", ")}
                  </p>
                )}
              </div>
            ))}
          {kind === "pms" && (
            <p>
              Use the dashboard journal every day for at least two consecutive
              cycles. Include days without symptoms.
            </p>
          )}
        </>
      )}
    </details>
  );
}
