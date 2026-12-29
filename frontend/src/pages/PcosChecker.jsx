import { useEffect, useState, useRef, useCallback } from "react";
import { trackerRows } from "./pcosTracker.js";
import {
  CalendarDays,
  Activity,
  Users,
  FileDown,
  Stethoscope,
  RotateCcw,
  ListChecks,
} from "lucide-react";
import {
  answerRows,
  reportSections,
  flags,
  symptoms,
  labels,
  summaries,
  displayLabel,
  displayValue,
} from "./pcosReport.js";
import { download } from "./pcosReportPdf.js";
import { apiFetch, API_BASE } from "../api/http.js";
import "../styles/pcosV3.css";
const base = API_BASE + "/api/symptom-check";
const tri = [
  ["yes", "Yes"],
  ["no", "No"],
  ["unknown", "Not sure"],
];
function Answers({ rows }) {
  return (
    <dl>
      {rows.map(([k, v]) => (
        <div key={k}>
          <dt>{k}</dt>
          <dd>{v}</dd>
        </div>
      ))}
    </dl>
  );
}
const groupIcons = {
  "Menstrual history": CalendarDays,
  "Physical symptoms": Activity,
  "Family history": Users,
};
function Report({ report, heading, onFindDoctor, reset }) {
  const { stats, source, groups } = reportSections(report);
  const urgent = report.level === "URGENT";
  const title = labels[report.level] || report.level;
  return (
    <div className="pc-report" data-level={report.level}>
      <div className="pc-banner">
        <span className="pc-date">
          Saved · {report.createdAt?.slice(0, 16).replace("T", " · ")}
        </span>
        <h2 ref={heading} tabIndex={-1}>
          {title}
        </h2>
        {urgent ? (
          <p role="alert">
            Seek emergency care now. <a href="tel:112">Call 112 in India</a> or
            your local emergency number.
          </p>
        ) : (
          summaries[report.level] && <p>{summaries[report.level]}</p>
        )}
      </div>
      {stats.length > 0 && (
        <section className="pc-stats">
          <h3>Cycle at a glance</h3>
          <dl>
            {stats.map(([k, v]) => (
              <div key={k}>
                <dt>{k}</dt>
                <dd>{v}</dd>
              </div>
            ))}
          </dl>
          <small>{source}</small>
        </section>
      )}
      {groups.map(([name, items]) => {
        const Icon = groupIcons[name];
        return (
          <section className="pc-group" key={name}>
            <Icon size={19} aria-hidden="true" />
            <div>
              <h3>{name}</h3>
              <p>{items.join(" · ")}</p>
            </div>
          </section>
        );
      })}
      {report.nextSteps?.length > 0 && !urgent && (
        <section className="pc-plan">
          <h3>
            <ListChecks size={20} aria-hidden="true" /> Next steps
          </h3>
          <ol>
            {report.nextSteps.map((x) => (
              <li key={x}>{x}</li>
            ))}
          </ol>
        </section>
      )}
      {report.findings?.length > 0 && !urgent && (
        <details>
          <summary>How to interpret your answers</summary>
          <ul>
            {report.findings.map((x) => (
              <li key={x}>{x}</li>
            ))}
          </ul>
        </details>
      )}
      {!report.findings && (
        <p>Only the original answers were saved for this older check.</p>
      )}
      <details open={urgent}>
        <summary>Recorded answers and cycle details</summary>
        <Answers rows={answerRows(report.answers)} />
      </details>
      <p className="pc-limit">
        This summary describes reported symptoms. It cannot confirm or rule out
        PCOS or estimate your chance of having it.
      </p>
      <div className="pc-buttons">
        <button className="pv3-primary" onClick={() => download(report)}>
          <FileDown size={17} aria-hidden="true" />
          Download private PDF
        </button>
        {onFindDoctor && !urgent && (
          <button onClick={onFindDoctor}>
            <Stethoscope size={17} aria-hidden="true" />
            Find a doctor
          </button>
        )}
        {reset && (
          <button className="pv3-link" onClick={reset}>
            <RotateCcw size={16} aria-hidden="true" />
            Start again
          </button>
        )}
      </div>
    </div>
  );
}
export default function PcosChecker({
  user,
  onBack,
  onFindDoctor,
  onProfileMissing,
}) {
  const [stage, S] = useState("welcome"),
    [a, A] = useState({}),
    [selected, F] = useState([]),
    [profile, P] = useState(null),
    [snapshot, D] = useState(null),
    [load, L] = useState("loading"),
    [past, H] = useState([]),
    [result, R] = useState(null),
    [busy, B] = useState(false),
    [error, E] = useState("");
  const heading = useRef(null);
  const set = (k, v) =>
    A((old) => {
      const updated = { ...old, [k]: v };
      if ((k === "hairLoss" || k === "hairGrowth") && old[k] !== v)
        delete updated.rapid;
      return updated;
    });
  useEffect(() => {
    if (stage !== "welcome" || result) {
      heading.current?.focus({ preventScroll: true });
      heading.current?.scrollIntoView({ block: "start" });
    }
  }, [stage, result]);
  async function get(url) {
    const r = await apiFetch(url);
    if (!r.ok) throw Error("Could not load information");
    return r.json();
  }
  const history = useCallback(() => {
    get(`${base}/history?userId=${user.userId}`)
      .then((x) => H(x.filter((h) => h.category === "pcos")))
      .catch(() => H(null));
  }, [user.userId]);
  useEffect(() => {
    if (!user?.userId) return;
    let active = true;
    Promise.allSettled([
      get(`${API_BASE}/api/profile?userId=${user.userId}`),
      get(`${base}/pcos/v3/tracking`),
    ]).then(([p, d]) => {
      if (!active) return;
      P(p.status === "fulfilled" ? p.value : null);
      D(d.status === "fulfilled" ? d.value.snapshot : null);
      L(p.status === "fulfilled" ? "ready" : "missing");
    });
    history();
    return () => {
      active = false;
    };
  }, [user?.userId, history]);
  const follow = a.hairGrowth === true || a.hairLoss === true;
  const stages = [
    "welcome",
    "safety",
    "profile",
    "cycle",
    "symptoms",
    "review",
  ];
  const titles = {
    welcome: "Prepare for your appointment",
    safety: "Safety first",
    profile: "About you",
    cycle: "Menstrual health",
    symptoms: "Hormonal and physical signs",
    review: "Review your answers",
  };
  const index = stages.indexOf(stage);
  function question(k, label, options = tri) {
    return (
      <fieldset key={k}>
        <legend>{label}</legend>
        <div className="pv3-options">
          {options.map(([v, t]) => (
            <button
              type="button"
              key={String(v)}
              aria-pressed={a[k] === v}
              onClick={() => set(k, v)}
            >
              {t}
            </button>
          ))}
        </div>
      </fieldset>
    );
  }
  const valid =
    stage === "safety"
      ? selected.length > 0
      : stage === "profile"
        ? [
            "confirmed",
            "pregnancy",
            "diagnosis",
            "medication",
            "menarche",
            "family",
            "nursing",
          ].every((k) => a[k] !== undefined)
        : stage === "cycle"
          ? [
              "cycle",
              "gap",
              "frequency",
              "length",
              "changed",
              ...(snapshot && snapshot !== "0" ? ["tracking"] : []),
            ].every((k) => a[k] !== undefined)
          : stage === "symptoms"
            ? symptoms.every(([k]) => a[k] !== undefined) &&
              (!follow || a.rapid !== undefined)
            : true;
  const includeLogs = ["confirmed", "partial"].includes(a.tracking);
  const preview = Object.entries(a)
    .filter(([k]) => k !== "rapid" || follow)
    .map(([k, v]) => [displayLabel(k), displayValue(v)]);
  if (a.confirmed && profile)
    preview.unshift(
      ["Age", profile.age ?? "Unknown"],
      ["Height (cm)", profile.heightCm ?? "Unknown"],
      ["Weight (kg)", profile.weightKg ?? "Unknown"],
    );
  if (includeLogs) preview.push(...trackerRows(snapshot));
  async function submit(urgent = false) {
    B(true);
    E("");
    try {
      const body = urgent
        ? { flags: selected }
        : {
            ...a,
            tracking: a.tracking || "skip",
            snapshot: includeLogs ? snapshot : null,
            flags: ["none"],
            rapid: follow ? a.rapid : null,
          };
      const res = await apiFetch(`${base}/pcos/v3`, {
        method: "POST",
        body: JSON.stringify(body),
      });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) throw Error(data.message || "Assessment could not be saved");
      R(data);
      history();
    } catch (e) {
      E(e.message);
    } finally {
      B(false);
    }
  }
  function next() {
    if (stage === "safety" && selected.some((x) => x !== "none"))
      return submit(true);
    if (stage === "review") return submit();
    S(stages[index + 1]);
    E("");
  }
  function reset() {
    R(null);
    A({});
    F([]);
    S("welcome");
    E("");
    window.scrollTo(0, 0);
  }
  const urgent = selected.some((x) => x !== "none");
  return (
    <main className="pv3">
      <button className="pv3-link" onClick={onBack}>
        ← Dashboard
      </button>
      <header>
        <span>FEMORA / WOMEN'S HEALTH</span>
        <h1>PCOS assessment</h1>
        <p>
          Understand your reported symptoms and prepare for a clinical
          conversation.
        </p>
      </header>
      <div className="pv3-layout">
        <section className="pv3-card">
          {result ? (
            <Report
              report={result}
              heading={heading}
              onFindDoctor={onFindDoctor}
              reset={reset}
            />
          ) : (
            <>
              <div
                className="pv3-progress"
                aria-label="Assessment progress"
                role="progressbar"
                aria-valuenow={index + 1}
                aria-valuemin={0}
                aria-valuemax={stages.length}
              >
                <i
                  style={{ width: `${(100 * (index + 1)) / stages.length}%` }}
                />
              </div>
              <span className="pv3-kicker">
                STEP {index + 1} OF {stages.length}
              </span>
              <h2 ref={heading} tabIndex={-1}>
                {titles[stage]}
              </h2>
              {stage === "welcome" && (
                <>
                  <p>
                    Review your periods, skin and hair changes in one place.
                    You’ll get a personal summary and a private PDF to bring to
                    an appointment.
                  </p>
                  <p className="pv3-note">
                    Choose “Not sure” whenever you need to. You decide whether
                    to include tracker details. Saving adds this report to your
                    account. Eligible answers also run through an academic
                    model. Its score does not determine your guidance. Femora
                    cannot diagnose PCOS.
                  </p>
                  <p>
                    If you have severe symptoms now, seek emergency care rather
                    than waiting for this questionnaire.
                  </p>
                </>
              )}
              {stage === "safety" && (
                <>
                  <p>
                    These symptoms can need immediate medical attention
                    regardless of PCOS.
                  </p>
                  {[...flags, ["none", "None of these"]].map(([v, t]) => (
                    <label className="pv3-flag" key={v}>
                      <input
                        type="checkbox"
                        checked={selected.includes(v)}
                        onChange={() =>
                          F((old) =>
                            v === "none"
                              ? old.includes(v)
                                ? []
                                : ["none"]
                              : old.includes(v)
                                ? old.filter((x) => x !== v)
                                : [...old.filter((x) => x !== "none"), v],
                          )
                        }
                      />
                      {t}
                    </label>
                  ))}
                  {urgent && (
                    <p className="pv3-alert" role="alert">
                      Do not wait for a prediction. Seek emergency care now.{" "}
                      <a href="tel:112">Call 112 (India)</a>.
                    </p>
                  )}
                </>
              )}
              {stage === "profile" && (
                <>
                  <p className="pv3-note">
                    Saved profile:{" "}
                    {load === "loading"
                      ? "Loading…"
                      : profile
                        ? `Age ${profile.age ?? "unknown"} · Height ${profile.heightCm ?? "unknown"} cm · Weight ${profile.weightKg ?? "unknown"} kg`
                        : "Unavailable"}
                  </p>
                  {question(
                    "confirmed",
                    "Are these saved measurements current?",
                    [
                      ...(profile ? [[true, "Confirm"]] : []),
                      [false, "Not current / not sure"],
                    ],
                  )}
                  <button className="pv3-link" onClick={onProfileMissing}>
                    Update profile
                  </button>
                  {question(
                    "pregnancy",
                    "Are you pregnant or could you be pregnant?",
                  )}
                  {question(
                    "diagnosis",
                    "Have you previously been diagnosed with PCOS?",
                  )}
                  {question(
                    "medication",
                    "Are you using hormonal medication or contraception?",
                  )}
                  {question(
                    "nursing",
                    "Are you breastfeeding or have you recently given birth?",
                  )}
                  {question(
                    "family",
                    "Has a parent or sibling been diagnosed with PCOS?",
                  )}
                  {question("menarche", "How long since your first period?", [
                    ["first", "Under 1 year"],
                    ["oneToThree", "1 to under 3 years"],
                    ["over3", "3 years or more"],
                    ["unknown", "Not sure"],
                  ])}
                </>
              )}
              {stage === "cycle" && (
                <>
                  <div className="pv3-note">
                    <strong>Your tracker · last 12 months</strong>
                    {snapshot && snapshot !== "0" ? (
                      <>
                        <Answers rows={trackerRows(snapshot)} />
                        <p>
                          We count days between consecutive period starts.
                          Missing logs can leave gaps. Your answers below guide
                          the assessment.
                        </p>
                        {question(
                          "tracking",
                          "Include these details in your report?",
                          [
                            ["confirmed", "Yes, accurate"],
                            ["partial", "Yes, mark incomplete"],
                            ["skip", "Leave out"],
                          ],
                        )}
                      </>
                    ) : (
                      <p>
                        {snapshot === "0"
                          ? "No starts logged in the past year."
                          : "Tracker details unavailable."}{" "}
                        You can answer from memory.
                      </p>
                    )}
                  </div>
                  {question(
                    "cycle",
                    "Can you usually predict when your period will start?",
                    [
                      ["regular", "Yes, predictable"],
                      ["irregular", "No, it varies"],
                      ["unknown", "Not sure"],
                    ],
                  )}
                  {question(
                    "length",
                    "How many days are there from one period start to the next?",
                    [
                      "short",
                      "usual",
                      "long",
                      "veryLong",
                      "varies",
                      "unknown",
                    ].map((v) => [v, displayValue(v)]),
                  )}
                  {question(
                    "gap",
                    "Have you gone more than 90 days without a period in the past year?",
                  )}
                  {question(
                    "frequency",
                    "How many periods did you have in the past 12 months?",
                    [
                      ["under8", "Fewer than 8"],
                      ["eightplus", "8 or more"],
                      ["unknown", "Not sure"],
                    ],
                  )}
                  {question(
                    "changed",
                    "Has your usual cycle timing changed recently?",
                  )}
                </>
              )}
              {stage === "symptoms" && (
                <>
                  <p>
                    Include changes you manage with hair removal or other
                    treatments.
                  </p>
                  {symptoms.map(([k, t]) =>
                    question(
                      k,
                      {
                        weightGain:
                          "Have you gained weight recently without an obvious reason?",
                        hairGrowth:
                          "Have you noticed extra coarse hair on your chin, upper lip, chest or abdomen?",
                        skinDarkening:
                          "Have you noticed darker, thicker patches of skin around your neck or underarms?",
                        hairLoss:
                          "Is your scalp hair thinning or your part getting wider?",
                        pimples:
                          "Do you have acne that persists or keeps coming back?",
                      }[k] || t,
                      [
                        [true, "Yes"],
                        [false, "No"],
                        [null, "Not sure"],
                      ],
                    ),
                  )}
                  {follow &&
                    question(
                      "rapid",
                      "Did the hair changes appear or worsen rapidly?",
                    )}
                  {follow && a.rapid === "yes" && (
                    <p role="alert" className="pv3-note">
                      Arrange prompt medical review for rapid hair changes.
                    </p>
                  )}
                </>
              )}
              {stage === "review" && (
                <>
                  <p>
                    Check your answers before adding this report to your
                    history.
                  </p>
                  <Answers
                    rows={[["Urgent symptoms", "None reported"], ...preview]}
                  />
                  <div className="pv3-options">
                    {["safety", "profile", "cycle", "symptoms"].map((k) => (
                      <button key={k} onClick={() => S(k)}>
                        Edit · {titles[k]}
                      </button>
                    ))}
                  </div>
                  <p className="pv3-note">
                    If severe symptoms have developed, seek emergency care now.
                  </p>
                </>
              )}
              {error && (
                <p role="alert" className="pv3-alert">
                  {error}
                </p>
              )}
              <div className="pv3-actions">
                <button
                  disabled={index === 0 || busy}
                  onClick={() => S(stages[index - 1])}
                >
                  Back
                </button>
                <button
                  className="pv3-primary"
                  disabled={!valid || busy}
                  onClick={next}
                >
                  {busy
                    ? "Saving…"
                    : stage === "review"
                      ? "Save & view summary"
                      : stage === "safety" && urgent
                        ? "Save urgent guidance"
                        : "Continue"}
                </button>
              </div>
            </>
          )}
        </section>
        <aside className="pv3-card pv3-side">
          {!result && (
            <nav aria-label="Assessment steps">
              <ol>
                {stages.map((key, i) => (
                  <li
                    key={key}
                    aria-current={key === stage ? "step" : undefined}
                  >
                    <span>{i < index ? "✓" : i + 1}</span>
                    {titles[key]}
                  </li>
                ))}
              </ol>
            </nav>
          )}
          <h3>Recent assessments</h3>
          <p>Open a saved report to review your answers or download a copy.</p>
          {past === null && (
            <p>
              Couldn’t load saved reports.{" "}
              <button onClick={history}>Retry</button>
            </p>
          )}
          {past?.length === 0 && <p>No available history.</p>}
          {past?.map((h) => (
            <details key={h.id}>
              <summary>
                {h.createdAt?.slice(0, 16).replace("T", " · ")} ·{" "}
                {labels[h.level] || h.level}
              </summary>
              {/^v[34];/.test(h.answers) ? (
                <Report report={h} />
              ) : (
                <p>Legacy assessment: {h.answers || "No details saved"}</p>
              )}
            </details>
          ))}
        </aside>
      </div>
    </main>
  );
}
