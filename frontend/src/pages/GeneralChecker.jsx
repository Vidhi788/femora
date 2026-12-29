import { useState, useEffect } from "react";
import DiaryReview from "../components/DiaryReview.jsx";
import { jsPDF } from "jspdf";
import { apiFetch, API_BASE } from "../api/http.js";
import "../styles/pcosV3.css";
import "../styles/womensHealth.css";
const base = API_BASE + "/api/symptom-check";
const safety = [
  ["chest", "Chest pain or difficulty breathing now?"],
  ["faint", "Fainting or feeling about to faint?"],
  ["severePain", "Sudden or severe pelvic or abdominal pain?"],
  ["severeBleeding", "Very heavy bleeding, such as soaking a pad every hour?"],
  ["pregnancyPain", "Possible pregnancy with pelvic pain or bleeding?"],
  ["selfHarm", "Thoughts of harming yourself or feeling unsafe now?"],
];
const configs = {
  endometriosis: [
    "Endometriosis",
    [
      ["heavy", "Heavy menstrual bleeding?"],
      ["periodPain", "Painful periods?"],
      ["sexPain", "Pain during sex, if applicable?"],
      ["pelvic", "Pelvic pain?"],
      ["irregular", "Irregular or missed periods?"],
      ["abdominal", "Abdominal pain or pressure?"],
      ["back", "Back pain?"],
      ["bowel", "Painful bowel movements?"],
      ["fatigue", "Persistent fatigue?"],
      ["urine", "Painful urination?"],
      [
        "cyclic",
        "Do pelvic, bowel or bladder symptoms worsen around your period?",
      ],
      ["impact", "Do symptoms interfere with daily activities?"],
      ["persistent", "Have pelvic symptoms persisted or kept coming back?"],
      [
        "family",
        "Has a parent, sibling or child been diagnosed with endometriosis?",
      ],
    ],
  ],
  period_pain: [
    "Period Pain",
    [
      ["periodPain", "Pain during periods?"],
      ["impact", "Do symptoms interfere with daily activities?"],
      ["worsening", "Is pain new or getting worse?"],
      ["heavy", "Heavy menstrual bleeding?"],
      ["nausea", "Nausea or vomiting with periods?"],
      ["fatigue", "Fatigue with periods?"],
      ["headache", "Headache with periods?"],
      ["between", "Does pelvic pain also occur between periods?"],
      [
        "prolonged",
        "Does pain continue beyond the first few days of bleeding?",
      ],
    ],
  ],
  pms: [
    "PMS",
    [
      ["before", "Do symptoms appear before your period?"],
      ["relief", "Do they improve after your period begins?"],
      ["mood", "Mood changes or irritability?"],
      ["physical", "Bloating, breast tenderness or other physical symptoms?"],
      [
        "repeated",
        "Did this pattern occur in at least two consecutive cycles?",
      ],
      [
        "clearDays",
        "Do you get days free of these symptoms after your period?",
      ],
      ["impact", "Do symptoms interfere with daily activities?"],
    ],
  ],
  menopause: [
    "Menopause",
    [
      ["noPeriods", "Have you gone 12 consecutive months without a period?"],
      [
        "hormones",
        "Hormonal medication, contraception or surgery affecting periods?",
      ],
      ["hot", "Hot flashes or night sweats?"],
      ["changing", "Changes in your menstrual pattern?"],
      ["postBleeding", "Bleeding after 12 months without periods?"],
      ["sleep", "Has your sleep become disrupted?"],
      ["dryness", "Have you noticed vaginal dryness or discomfort?"],
      ["impact", "Do symptoms interfere with daily activities?"],
    ],
  ],
};
const descriptions = {
  endometriosis:
    "Endometriosis occurs when tissue similar to the uterine lining grows outside the uterus. It can cause pelvic pain and painful periods.",
  period_pain:
    "Dysmenorrhea means menstrual cramps before or during a period. Explore how pain affects your daily life.",
  pms: "Premenstrual syndrome involves physical and emotional symptoms before a period that usually improve after it begins.",
  menopause:
    "Menopause marks 12 consecutive months without a period when there is no other cause. Explore menstrual changes and related symptoms.",
};
const pretty = (v) =>
  ({ yes: "Yes", no: "No", unknown: "Not sure / not applicable" })[v] || v;
const pregnancy = ["pregnancy", "Are you pregnant or could you be pregnant?"];
const labels = Object.fromEntries([
  ...safety,
  pregnancy,
  ...Object.values(configs).flatMap((v) => v[1]),
]);
const title = (k) => configs[k?.replace("wh_", "")]?.[0] || "Assessment";
const level = (l) =>
  ({
    URGENT: "Get medical help now",
    INSUFFICIENT: "We need more safety information",
    PROMPT_REVIEW: "See a doctor soon",
    REVIEW: "Keep track of your symptoms",
    MONITOR: "Self-care and monitoring",
  })[l] || l;
const rawRows = (s) =>
  String(s || "")
    .split(";")
    .filter((v) => v.includes("="))
    .map((v) => v.split("="));
const rows = (s) =>
  rawRows(s).filter(([k]) => !["profileAge", "profileName"].includes(k));
function savedPerson(r) {
  if (r.person) return r.person;
  const m = Object.fromEntries(rawRows(r.answers));
  if (!m.profileName) return null;
  try {
    const b = m.profileName.replace(/-/g, "+").replace(/_/g, "/");
    return {
      name: new TextDecoder().decode(
        Uint8Array.from(atob(b), (c) => c.charCodeAt(0)),
      ),
      age: m.profileAge === "unknown" ? null : Number(m.profileAge),
    };
  } catch {
    return null;
  }
}
const warnings = {
  endometriosis:
    "Get medical help now for sudden severe pelvic pain, fainting, very heavy bleeding or possible pregnancy with pain or bleeding.",
  period_pain:
    "Get medical help now for sudden severe pain, fainting or very heavy bleeding. See a doctor if cramps worsen or disrupt your routine.",
  pms: "Get immediate help if you feel unable to keep yourself safe. Speak with a doctor if mood changes persist or affect your daily life.",
  menopause:
    "Get urgent help for very heavy bleeding, severe pain or fainting. Any bleeding after menopause should be checked, even if light.",
};
const warning = (r) =>
  warnings[r.category?.replace("wh_", "")] ||
  "Get medical help now if you have severe or sudden symptoms.";
const carePlan = (r) => [...new Set(r.nextSteps || [])].slice(1);
function pdf(r, person) {
  if (!confirm("Download your private health report?")) return;
  const d = new jsPDF({ unit: "mm", format: "a4" });
  let y = 0;
  const plum = [112, 72, 103],
    ink = [48, 38, 47];
  const clean = (v) =>
    String(v ?? "Not provided")
      .replace(/[–—]/g, "-")
      .replace(/[‘’]/g, "'")
      .replace(/[“”]/g, '"');
  function header() {
    d.setFillColor(...plum);
    d.rect(0, 0, 210, 27, "F");
    d.setTextColor(255, 255, 255);
    d.setFont("helvetica", "bold");
    d.setFontSize(21);
    d.text("femora.", 18, 13);
    d.setFontSize(9);
    d.text("PRIVATE & CONFIDENTIAL", 192, 13, { align: "right" });
    d.setFont("helvetica", "normal");
    d.text("WOMEN'S HEALTH ASSESSMENT", 18, 21);
    y = 36;
  }
  function ensure(h) {
    if (y + h > 273) {
      d.addPage();
      header();
    }
  }
  function text(v, size = 11, bold = false, color = ink) {
    d.setFont("helvetica", bold ? "bold" : "normal");
    d.setFontSize(size);
    const lines = d.splitTextToSize(clean(v), 174);
    for (const l of lines) {
      ensure(6);
      d.setFont("helvetica", bold ? "bold" : "normal");
      d.setFontSize(size);
      d.setTextColor(...color);
      d.text(l, 18, y);
      y += size >= 16 ? 8 : 5.5;
    }
    y += 3;
  }
  function section(v) {
    ensure(22);
    d.setFillColor(247, 240, 245);
    d.roundedRect(16, y - 5, 178, 10, 2, 2, "F");
    text(v, 12, true, plum);
    y += 3;
  }
  header();
  text(title(r.category) + " assessment", 19, true, plum);
  section("01 / Personal information");
  text("Name: " + (person?.name || "Not provided"));
  text(
    "Age: " +
      (person?.age != null
        ? typeof person.age === "number"
          ? person.age + " years"
          : person.age
        : "Not provided"),
  );
  text("Assessment date: " + (r.createdAt?.slice(0, 10) || "Not provided"));
  text("Assessment ID: " + (r.id ?? "Not provided"));
  if (!savedPerson(r))
    text("Personal details were not saved with this older assessment.", 9);
  if (r.findings) {
    section("02 / Your assessment");
    text(r.heading || level(r.level), 15, true);
    text(r.meaning || "");
    text(level(r.level), 12, true, plum);
    if (r.nextSteps?.[0]) text(r.nextSteps[0]);
    section("03 / Understanding your symptoms");
    for (const f of r.findings) text(f);
    if (carePlan(r).length) {
      section("04 / Your care plan");
      carePlan(r).forEach((v, i) => text(i + 1 + ". " + v));
    }
    section((carePlan(r).length ? "05" : "04") + " / When to get help");
    text(warning(r));
  } else {
    text("Historical summary only. Original guidance was not saved.", 11, true);
    text(level(r.level));
  }
  section("Reported answers");
  for (const [k, v] of rows(r.answers)) {
    text((labels[k] || k) + " - " + pretty(v), 10);
    d.setDrawColor(232, 222, 229);
    d.line(18, y - 2, 192, y - 2);
  }
  text("This report cannot confirm or rule out a medical condition.", 9);
  const n = d.getNumberOfPages();
  for (let i = 1; i <= n; i++) {
    d.setPage(i);
    d.setDrawColor(222, 210, 219);
    d.line(18, 281, 192, 281);
    d.setFont("helvetica", "normal");
    d.setFontSize(9);
    d.setTextColor(...plum);
    d.text("Femora | Private health information", 18, 287);
    d.text("Page " + i + " of " + n, 192, 287, { align: "right" });
  }
  d.save(
    "Femora-" +
      (r.category || "health") +
      "-" +
      (r.createdAt?.slice(0, 10) || "report") +
      ".pdf",
  );
}
async function get(url) {
  const res = await apiFetch(url);
  if (!res.ok) throw Error("Request failed");
  return res.json();
}
export default function GeneralChecker({ user, onBack, onFindDoctor }) {
  const [kind, K] = useState(null),
    [a, A] = useState({}),
    [i, I] = useState(0),
    [result, R] = useState(null),
    [busy, B] = useState(false),
    [err, E] = useState(""),
    [past, H] = useState([]),
    [profile, P] = useState(null),
    [cycle, D] = useState(null),
    [confirmed, C] = useState(null);
  async function history() {
    try {
      H(
        (await get(base + "/history?userId=" + user.userId)).filter((x) =>
          x.category.startsWith("wh_"),
        ),
      );
    } catch {
      E("Could not load assessment history.");
    }
  }
  useEffect(() => {
    let active = true;
    get(base + "/history?userId=" + user.userId)
      .then((rows) => {
        if (active) H(rows.filter((x) => x.category.startsWith("wh_")));
      })
      .catch(() => {
        if (active) E("Could not load assessment history.");
      });
    get(API_BASE + "/api/profile?userId=" + user.userId)
      .then((v) => {
        if (active) P(v);
      })
      .catch(() => {});
    get(API_BASE + "/api/cycle/summary")
      .then((v) => {
        if (active) D(v);
      })
      .catch(() => {});
    return () => {
      active = false;
    };
  }, [user.userId]);
  const core = kind ? configs[kind][1] : [];
  const sections = kind
    ? [
        ["Safety screening", safety],
        [
          "Your symptoms",
          [pregnancy, ...core.slice(0, Math.ceil(core.length / 2))],
        ],
        ["Additional details", core.slice(Math.ceil(core.length / 2))],
      ]
    : [];
  const questions = sections.flatMap((s) => s[1]);
  const section = sections[i];
  function start(k) {
    K(k);
    A({});
    I(0);
    R(null);
    C(null);
    E("");
  }
  async function submit(answers) {
    B(true);
    E("");
    try {
      const res = await apiFetch(base + "/women", {
        method: "POST",
        body: JSON.stringify({
          condition: kind,
          answers,
          confirmedAge: confirmed,
        }),
      });
      const data = await res.json();
      if (!res.ok) throw Error(data.message || "Assessment failed");
      R(data);
      history();
    } catch (e) {
      E(e.message);
    } finally {
      B(false);
    }
  }
  function next() {
    if (i === 0 && safety.some(([k]) => a[k] !== "no")) {
      submit(a);
      return;
    }
    I(i + 1);
  }
  function answer(k, v) {
    const updated = { ...a, [k]: v };
    A(updated);
    if (i === 0 && v === "yes") submit(updated);
  }
  return (
    <main className="pv3 wh">
      <button onClick={kind ? () => start(null) : onBack}>Back</button>
      <header>
        <span>FEMORA / WOMEN'S HEALTH</span>
        <h1>{kind ? title(kind) : "Understand your body."}</h1>
        <p>
          {kind
            ? descriptions[kind]
            : "Supportive guidance for every stage of womanhood. Not a medical diagnosis."}
        </p>
      </header>
      {err && (
        <p role="alert" className="pv3-alert">
          {err}
        </p>
      )}
      {!kind ? (
        <div className="wh-grid">
          {Object.entries(configs).map(([k, [n]]) => (
            <button
              key={k}
              className="pv3-card wh-tile"
              onClick={() => start(k)}
            >
              <h2>{n}</h2>
              <p>{descriptions[k]}</p>
              <span>Start assessment →</span>
            </button>
          ))}
        </div>
      ) : result ? (
        <section className="wh-result" aria-live="polite">
          <div className="wh-hero">
            <span className="pv3-kicker">YOUR PERSONALIZED ASSESSMENT</span>
            <h2>{result.heading || level(result.level)}</h2>
            <p>{result.meaning}</p>
          </div>
          <div className="pv3-card wh-care">
            <span className="pv3-kicker">RECOMMENDED NEXT STEP</span>
            <h3>{level(result.level)}</h3>
            <p>{result.nextSteps[0]}</p>
          </div>
          <section className="pv3-card">
            <h3>Understanding your symptoms</h3>
            {result.findings.map((x, j) => (
              <p className="wh-finding" key={j}>
                {x}
              </p>
            ))}
            <details>
              <summary>View your reported answers</summary>
              <dl>
                {rows(result.answers).map(([k, v]) => (
                  <div key={k}>
                    <dt>{labels[k] || k}</dt>
                    <dd>{pretty(v)}</dd>
                  </div>
                ))}
              </dl>
            </details>
          </section>
          {carePlan(result).length > 0 && (
            <section className="pv3-card">
              <h3>What you can do</h3>
              <ol className="wh-plan">
                {carePlan(result).map((x, j) => (
                  <li key={j}>{x}</li>
                ))}
              </ol>
            </section>
          )}
          <section className="pv3-card">
            <h3>When to seek help sooner</h3>
            <p>{warning(result)}</p>
          </section>
          <p className="pv3-note">
            This guidance is based on your reported answers. It cannot confirm
            or exclude a medical condition.
          </p>
          <div className="pv3-options">
            <button onClick={() => pdf(result, result.person)}>
              Download report
            </button>
            <button onClick={onFindDoctor}>Find a doctor</button>
            <button onClick={() => start(null)}>All assessments</button>
          </div>
        </section>
      ) : (
        <section className="pv3-card">
          <div className="pv3-progress">
            <i style={{ width: (100 * i) / sections.length + "%" }} />
          </div>
          {section ? (
            <>
              <span className="pv3-kicker">
                Section {i + 1} of {sections.length}
              </span>
              <h2>{section[0]}</h2>
              {i === 0 && (
                <p>
                  Check these warning signs before continuing. If any apply,
                  seek emergency care now.
                </p>
              )}
              {i === 1 && <DiaryReview kind={kind} cycle={cycle} />}
              {i === 1 && (
                <div className="pv3-note">
                  <h3>Confirm your details</h3>
                  {cycle?.lastPeriodDate && (
                    <p>
                      Last recorded start · {cycle.lastPeriodDate} ·{" "}
                      {cycle.dialMode === "PAUSED"
                        ? "Predictions paused"
                        : cycle.pattern}
                      .{" "}
                      {cycle.lastPeriodStale
                        ? "Check for missing entries in your tracker."
                        : ""}
                    </p>
                  )}
                  <p>
                    Name: {user.name || "Not provided"} · Age:{" "}
                    {profile?.age ?? "Unavailable"}
                  </p>
                  <p>
                    If your age is incorrect or missing, return to your profile
                    and update it before continuing.
                  </p>
                  <button
                    type="button"
                    disabled={
                      !Number.isInteger(profile?.age) ||
                      profile.age < 1 ||
                      profile.age > 120
                    }
                    aria-pressed={confirmed === profile?.age}
                    onClick={() => C(profile.age)}
                  >
                    {confirmed !== null ? "Age confirmed" : "Confirm my age"}
                  </button>
                </div>
              )}
              {section[1].map(([k, l]) => (
                <fieldset className="wh-question" key={k}>
                  <legend>{l}</legend>
                  <div className="pv3-options">
                    {[
                      ["yes", "Yes"],
                      ["no", "No"],
                      ["unknown", "Not sure / not applicable"],
                    ].map(([v, label]) => (
                      <button
                        key={v}
                        disabled={busy}
                        aria-pressed={a[k] === v}
                        onClick={() => answer(k, v)}
                      >
                        {label}
                      </button>
                    ))}
                  </div>
                </fieldset>
              ))}
              <div className="pv3-actions">
                <button disabled={!i || busy} onClick={() => I(i - 1)}>
                  Previous
                </button>
                <button
                  className="pv3-primary"
                  disabled={
                    busy ||
                    (i === 1 && confirmed === null) ||
                    section[1].some(([k]) => !a[k])
                  }
                  onClick={next}
                >
                  {busy ? "Saving…" : "Continue"}
                </button>
              </div>
            </>
          ) : (
            <>
              <h2>Review your answers</h2>
              <dl>
                {questions.map(([k, l]) => (
                  <div key={k}>
                    <dt>{l}</dt>
                    <dd>{pretty(a[k])}</dd>
                  </div>
                ))}
              </dl>
              <p>Submitting saves your answers to your account.</p>
              <button disabled={busy} onClick={() => I(i - 1)}>
                Previous
              </button>{" "}
              <button
                className="pv3-primary"
                disabled={busy}
                onClick={() => submit(a)}
              >
                {busy ? "Saving…" : "Get guidance"}
              </button>
            </>
          )}
        </section>
      )}
      <section className="pv3-card wh-history">
        <h2>Recent assessments</h2>
        {!past.length && <p>No recent Women's Health assessments.</p>}
        {past.map((x) => (
          <details key={x.id}>
            <summary>
              {title(x.category)} · {level(x.level)} ·{" "}
              {x.createdAt?.slice(0, 10)}
            </summary>
            <dl>
              {rows(x.answers).map(([k, v]) => (
                <div key={k}>
                  <dt>{labels[k] || k}</dt>
                  <dd>{pretty(v)}</dd>
                </div>
              ))}
            </dl>
            <button onClick={() => pdf(x, savedPerson(x))}>
              Download summary
            </button>
          </details>
        ))}
      </section>
    </main>
  );
}
