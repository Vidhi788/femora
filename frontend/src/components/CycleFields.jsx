import { needsLengthCheck } from "../utils/cycleForm.js";
import "./adaptiveCycle.css";

const contexts = ["PCOS", "Thyroid condition", "Hormonal contraception", "Pregnancy",
  "Postpartum", "Breastfeeding", "Perimenopause", "Menopause", "Before first period"];

export default function CycleFields({ value, setValue, today, register=false }) {
  const patch = fields => setValue(current => ({ ...current, ...fields }));
  const bind = name => ({
    value: value[name] ?? "",
    onChange: e => patch({ [name]: e.target.value })
  });
  const selected = (value.cycleContext || "").split(",").filter(Boolean);
  const starts = value.previousStarts || [];
  const dates = [value.lastPeriodDate, ...starts].filter(Boolean);
  const gaps = dates.slice(1).map((date,i) => (Date.parse(dates[i])-Date.parse(date))/86400000);
  const unusual = gaps.some(g => g < 21 || g > 38 || (value.averageCycleLength && Math.abs(g-value.averageCycleLength)>7));
  const changeDate = (i,date) => patch({previousStarts: starts.map((v,j) => i===j ? date : v)});
  return <div className="cy cy-fields">
    <p>Optional · Leave dates blank if you’re unsure. Count from the first day of one period to the first day of the next.</p>
    {register && <label>Latest period start
      <input type="date" max={today} value={value.lastPeriodDate} onChange={e=>patch({
        lastPeriodDate:e.target.value, previousStarts:e.target.value ? starts : []
      })}/>
    </label>}
    {register && value.lastPeriodDate && <>
      {starts.length===0 && <small>Remember another date? Add up to 12 previous starts, newest first. You can skip this.</small>}
      {starts.map((date,i)=><div className="cy-row" key={i}>
        <label>Previous start {i+1}<input type="date" max={i===0 ? value.lastPeriodDate : starts[i-1] || today}
          value={date} onChange={e=>changeDate(i,e.target.value)}/></label>
        <button type="button" aria-label={`Remove previous start ${i+1}`} onClick={()=>patch({previousStarts:starts.filter((_,j)=>i!==j)})}>Remove</button>
      </div>)}
      {starts.length<12 && <button type="button" onClick={()=>patch({previousStarts:[...starts,""]})}>+ Add an earlier period</button>}
      {gaps.length>0 && <>
        <p>Intervals in days · {gaps.join(" / ")}{unusual && " · Please check these dates for missing entries or spotting."}</p>
        <label>Were these consecutive period starts?
          <select {...bind("series")}><option value="">Choose one</option><option value="yes">Yes, these are separate periods</option>
            <option value="no">I missed a start or I’m unsure</option></select>
        </label>
      </>}
    </>}
    <div className="cy-columns">
      <label>Cycle length (days)
        <input type="number" min="1" max="365" placeholder="e.g. 28" value={value.averageCycleLength ?? ""}
          onChange={e=>patch({averageCycleLength:e.target.value,confirmedLength:false})}/>
        <small>First day of one period to the first day of the next.</small>
      </label>
      <label>Bleeding duration (days)
        <input type="number" min="1" max="100" placeholder="e.g. 5" {...bind("periodDuration")}/>
        <small>Days you usually bleed during one period.</small>
      </label>
    </div>
    {needsLengthCheck(value) && <div className="cy-clarify">
      <strong>Did you mean {value.averageCycleLength} days of bleeding?</strong>
      <p>For example, if bleeding lasts 5 days and periods start 28 days apart, enter 28 for cycle length and 5 for bleeding.</p>
      {!value.periodDuration && <button type="button" onClick={()=>patch({
        periodDuration:value.averageCycleLength,averageCycleLength:"",confirmedLength:false
      })}>Move to bleeding duration</button>}
      <label className="cy-check">
        <input type="checkbox" checked={Boolean(value.confirmedLength)} onChange={e=>patch({confirmedLength:e.target.checked})}/>
        I confirm my period starts are {value.averageCycleLength} days apart.
      </label>
    </div>}
    <label>How consistent is your timing?
      <select {...bind("regularCycles")}>
        <option value="unknown">I’m not sure</option><option value="yes">Usually consistent</option>
        <option value="no">Early, late or variable</option>
      </select>
    </label>
    <details open={value.regularCycles==="no" || Boolean(value.cycleMinDays)}>
      <summary>Know a range instead?</summary>
      <div className="cy-columns">
        <label>Shortest (days)<input type="number" min="1" max="365" {...bind("cycleMinDays")}/></label>
        <label>Longest (days)<input type="number" min="1" max="365" {...bind("cycleMaxDays")}/></label>
      </div>
      <small>A range takes priority over a single reported length.</small>
    </details>
    <details><summary>Health and life stage · optional</summary>
      <p>Pregnancy, postpartum, hormonal contraception, menopause and the time before your first period pause forecasts and scheduled emails.</p>
      {contexts.map(c=><label className="cy-check" key={c}>
        <input type="checkbox" checked={selected.includes(c)} onChange={e=>patch({
          cycleContext:(e.target.checked ? [...selected,c] : selected.filter(v=>v!==c)).join(",")
        })}/>{c}</label>)}
    </details>
    <label className="cy-check"><input type="checkbox" checked={Boolean(value.predictionPaused)}
      onChange={e=>patch({predictionPaused:e.target.checked})}/>Pause predictions and scheduled emails</label>
  </div>;
}
