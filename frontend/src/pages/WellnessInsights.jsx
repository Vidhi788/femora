import { useEffect, useState } from "react";
import { Activity, ArrowLeft, ArrowUpRight, Droplets, Moon, Smile, Sparkles, RefreshCw, ShieldCheck } from "lucide-react";
import { getTodayWellness, getWellnessHistory, getWellnessInsights } from "../api/wellnessApi.js";
import "../styles/wellnessInsights.css";

const categories = { SLEEP: [Moon, "sleep"], HYDRATION: [Droplets, "water"], MOOD: [Smile, "mood"] };
function History({ records, date, field, title, unit, tone, Icon }) {
  const lookup = new Map(records.map(row => [row.date, row[field]]));
  const days = Array.from({ length: 7 }, (_, i) => {
    const d = new Date(`${date}T00:00:00Z`);
    d.setUTCDate(d.getUTCDate() - 6 + i);
    const iso = d.toISOString().slice(0, 10);
    return { iso, label: d.toLocaleDateString(undefined, { day: "numeric", month: "short", timeZone: "UTC" }), value: lookup.get(iso) };
  });
  const max = Math.max(8, ...days.map(d => d.value ?? 0));
  return <article className={`dash-card wi-chart wi-${tone}`}>
    <div className="wi-card-heading"><Icon size={20}/><h3>{title}</h3><small>{unit}</small></div>
    <div className="wi-chart-body"><div className="wi-axis"><span>{max}</span><span>{max / 2}</span><span>0</span></div><div className="wi-bars">
      {days.map(d => <div className="wi-day" key={d.iso} title={`${d.label}: ${d.value == null ? "Not logged" : `${d.value} ${unit}`}`}>
        <span className="wi-bar-value">{d.value ?? "—"}</span><div className="wi-track">{d.value != null && <div className="wi-fill" style={{height: `${d.value / max * 100}%`}}/>}</div><small>{d.label}</small>
      </div>)}
    </div></div><p className="wi-muted">— Not logged · 0 is a recorded zero</p>
  </article>;
}
export default function WellnessInsights({ onBack }) {
  const [retry, setRetry] = useState(0);
  const [result, setResult] = useState(null);
  useEffect(() => {
    let cancelled = false;
    Promise.allSettled([getTodayWellness(), getWellnessInsights(), getWellnessHistory()]).then(([today, insights, history]) => {
      if (!cancelled) setResult({ retry, today, insights, history });
    });
    return () => { cancelled = true; };
  }, [retry]);
  const ready = result?.retry === retry;
  const today = ready && result.today.status === "fulfilled" ? result.today.value : null;
  const insights = ready && result.insights.status === "fulfilled" && Array.isArray(result.insights.value) ? result.insights.value : null;
  const history = ready && result.history.status === "fulfilled" && Array.isArray(result.history.value) ? result.history.value : null;
  const goal = today?.hydrationGoal || 8;
  return <div className="wi-page">
    <div className="wi-toolbar"><button className="btn btn-ghost" onClick={onBack}><ArrowLeft size={16}/> Overview</button><button className="btn btn-ghost" disabled={!ready} onClick={() => setRetry(n => n + 1)}><RefreshCw size={16}/> Refresh</button></div>
    <header className="wi-hero"><div><p className="wi-eyebrow">YOUR PERSONAL WELLNESS SPACE</p><h1>Small steps, healthier days.</h1><p>Understand your daily habits with guidance tailored to your check-ins.</p></div><Sparkles className="wi-hero-icon" size={64} aria-hidden="true"/></header>
    {!ready ? <p role="status" className="dash-card">Loading your wellness insights…</p> : <>
      <section className="wi-section"><h2>Today's wellness snapshot</h2>{!today ? <p role="alert">Could not load today's check-in. Try Refresh.</p> : <div className="wi-snapshot">
        <article className="dash-tile tile-sage"><div className="dash-tile-top"><Droplets size={20}/> Hydration</div><p className="dash-tile-value">{today.hydrationCups ?? "—"}<small>/ {goal} cups</small></p><div className="dash-meter"><span style={{width:`${Math.min(100,(today.hydrationCups ?? 0)/goal*100)}%`}}/></div><p className="dash-tile-hint">{today.hydrationCups == null ? "Not logged" : today.hydrationCups >= goal ? "Tracking goal reached" : `${goal-today.hydrationCups} cups to your goal`}</p></article>
        <article className="dash-tile tile-plum"><div className="dash-tile-top"><Moon size={20}/> Sleep</div><p className="dash-tile-value">{today.sleepHours ?? "—"}<small>hours</small></p><p className="dash-tile-hint">Last night's sleep</p></article>
        <article className="dash-tile tile-gold"><div className="dash-tile-top"><Smile size={20}/> Mood</div><p className="dash-tile-value wi-mood-value">{today.mood || "—"}</p><p className="dash-tile-hint">Today's check-in</p></article>
      </div>}</section>
      <section className="wi-section"><h2>Personalized for you</h2><p className="wi-muted">Based on your recorded habits, not a diagnosis.</p>{insights === null ? <p role="alert">Could not load recommendations. Try Refresh.</p> : insights.length === 0 ? <p>No recommendations available yet.</p> : <div className="wi-insights">{insights.map((item,i) => {
        const [Icon,tone] = categories[item.category] || [Activity,"other"];
        const safe = typeof item.sourceUrl === "string" && /^https:\/\/(www\.)?(cdc\.gov|nhs\.uk|who\.int)(\/|$)/i.test(item.sourceUrl);
        return <article className={`dash-card wi-insight wi-${tone}`} key={`${item.ruleId}-${i}`}><div className="wi-icon"><Icon size={23}/></div><div className="wi-insight-copy"><p className="wi-eyebrow">{item.category}</p><h3>{item.title}</h3><p>{item.message}</p><details><summary>Why this recommendation?</summary><p>{item.reason}</p></details>{safe && <a className="wi-source" href={item.sourceUrl} target="_blank" rel="noopener noreferrer">Source: {item.source} <ArrowUpRight size={14}/></a>}</div></article>;
      })}</div>}</section>
      <section className="wi-section"><div className="wi-section-heading"><h2>Your wellness journey</h2><span className="wi-period">Last 7 days</span></div>{history && today?.date ? <div className="wi-charts"><History records={history} date={today.date} field="hydrationCups" title="Hydration" unit="cups" tone="water" Icon={Droplets}/><History records={history} date={today.date} field="sleepHours" title="Sleep" unit="hours" tone="sleep" Icon={Moon}/></div> : <p role="alert">Could not load wellness history. Try Refresh.</p>}</section>
    </>}
    <footer className="wi-disclaimer"><ShieldCheck size={20}/><p>Educational wellness guidance, not a medical diagnosis. Individual needs may vary.</p></footer>
  </div>;
}
