import './cycleTrackingView.css';

export default function CycleTrackingView({ summary, periodText, onLog }) {
  const intervals = (summary.recordedIntervals || []).filter(n => Number.isFinite(n) && n > 0);
  const average = intervals.length ? Math.round(intervals.reduce((a,b)=>a+b,0)/intervals.length*10)/10 : null;
  const day = summary.cycleDay;
  const hasDate = Boolean(summary.lastPeriodDate);
  const overdue = summary.lastPeriodStale && summary.daysToNextPeriod != null;
  const preliminary = summary.predictionStatus === 'SELF_REPORTED_ESTIMATE' && summary.daysToNextPeriod != null;
  const variable = intervals.length > 1 && Math.max(...intervals)-Math.min(...intervals) > 9;
  const latest = intervals.at(-1);
  let title = 'Learning your cycle', message = 'Keep recording your period start dates so Femora can learn your pattern.';
  let center = day > 0 ? `Day ${day}` : 'Start here', label = day > 0 ? 'Since last recorded start' : 'Your personal cycle tracker';
  if (!hasDate) { title = 'Every cycle starts somewhere'; message = 'Log the first day of your latest period to begin tracking.'; }
  else if (overdue) { center = summary.daysToNextPeriod === 0 ? 'Due today' : `${Math.abs(summary.daysToNextPeriod)} days`; label = summary.daysToNextPeriod === 0 ? 'Estimated period date' : 'Later than estimated'; title = 'Has your period started?'; message = 'Log the actual start date when it begins. If pregnancy is possible, consider taking a pregnancy test.'; }
  else if (day === 1) { title = 'A new cycle begins'; message = 'Your period start is recorded. Keep tracking how you feel.'; label = 'New period recorded'; }
  else if (variable) { title = 'Your recorded intervals vary'; message = 'Your recent period dates are spaced differently. A reliable next-period estimate is not available yet.'; }
  else if (latest != null && latest < 24) { title = 'A shorter recorded interval'; message = 'Your latest recorded starts were close together. Keep tracking and check whether the dates are correct.'; }
  else if (latest != null && latest > 38) { title = 'A longer recorded interval'; message = 'Your latest recorded starts were farther apart. Keep tracking actual dates.'; }
  else if (preliminary) { title = 'Your preliminary estimate'; message = `${periodText}, based on your reported cycle length. More recorded dates will help refine this estimate.`; }
  return <div className="fct-view">
    <div className={'fct-ring'+(day===1&&!overdue?' fct-new':'')}>
      <svg viewBox="0 0 240 240" aria-hidden="true"><circle cx="120" cy="120" r="99" fill="none" stroke="currentColor" strokeOpacity=".18" strokeWidth="14" strokeDasharray="3 5"/><circle cx="120" cy="120" r="82" fill="currentColor" fillOpacity=".045"/></svg>
      <div className="fct-center"><span>{overdue?'PERIOD CHECK-IN':'YOUR CYCLE'}</span><strong>{center}</strong><small>{label}</small></div>
    </div>
    <h3>{title}</h3><p>{message}</p>
    {preliminary && !overdue && <div className="fct-estimate">Preliminary estimate: {periodText}</div>}
    {intervals.length > 0 && <><div className="fct-stats"><div><small>Average interval</small><strong>{average} days</strong></div><div><small>Latest interval</small><strong>{latest} days</strong></div></div>
    {intervals.length > 1 && <div className="fct-history"><strong>Recent recorded intervals</strong>{intervals.slice(-4).map((n,i)=><div className="fct-bar-row" key={i}><div className="fct-track"><div style={{width:`${n/Math.max(...intervals)*100}%`}}/></div><span>{n} days</span></div>)}</div>}</>}
    {summary.healthInsight && hasDate && !overdue && <p className="fct-note">{summary.healthInsight}</p>}
    {(!hasDate || overdue) && <button type="button" className="fct-log" onClick={onLog}>Log period</button>}
    {day===1 && !overdue && <div className="fct-care"><strong>Take care of yourself today</strong><p>Rest when needed and try gentle movement if comfortable.</p></div>}
  </div>;
}
