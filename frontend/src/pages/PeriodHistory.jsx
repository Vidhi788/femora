import { useEffect, useState } from "react";
import { apiFetch, API_BASE } from "../api/http.js";
import "../styles/periodHistory.css";
import { jsPDF } from "jspdf";

const day = 86400000;
const format = date => new Date(date + "T00:00:00Z").toLocaleDateString("en-GB", {day:"numeric",month:"short",year:"numeric",timeZone:"UTC"});
export default function PeriodHistory({userId, summary, userName}) {
  const [dates,setDates] = useState([]);
  const [status,setStatus] = useState("loading");
  const [filter,setFilter] = useState("all");
  const [expanded,setExpanded] = useState(false);
  const [page,setPage] = useState(0);
  const [from,setFrom] = useState("");
  const [to,setTo] = useState("");
  const [exportError,setExportError] = useState("");
  const [retry,setRetry] = useState(0);
  useEffect(() => {
    if (!userId) return;
    let active = true;
    setStatus("loading");
    (async () => {
      try {
        const res = await apiFetch(`${API_BASE}/api/cycle/history`);
        if (!res.ok) throw new Error("History unavailable");
        const data = await res.json();
        if (!Array.isArray(data)) throw new Error("Invalid history");
        if (active) {setDates(data);setStatus("ready");}
      } catch {if(active) setStatus("error");}
    })();
    return () => {active=false;};
  },[userId,summary,retry]);
  const rows = dates.map((date,i)=>({date,gap: i+1<dates.length ? Math.round((Date.parse(date)-Date.parse(dates[i+1]))/day):null}));
  const now = new Date();
  const today = new Intl.DateTimeFormat("en-CA",{timeZone:"Asia/Kolkata",year:"numeric",month:"2-digit",day:"2-digit"}).formatToParts(now);
  const part = type => Number(today.find(p=>p.type===type)?.value);
  const cutoff = /^\d+$/.test(filter) ? new Date(Date.UTC(part("year"),part("month")-1-Number(filter),1)) : null;
  if(cutoff) cutoff.setUTCDate(Math.min(part("day"),new Date(Date.UTC(cutoff.getUTCFullYear(),cutoff.getUTCMonth()+1,0)).getUTCDate()));
  const visible = rows.filter(r=>filter.startsWith("year:") ? r.date.startsWith(filter.slice(5)+"-") : filter==="custom" ? (!from||r.date>=from)&&(!to||r.date<=to) : !cutoff || Date.parse(r.date)>=cutoff.getTime());
  const years = [...new Set(dates.map(d=>d.slice(0,4)))];
  const pages = Math.max(1,Math.ceil(visible.length/5));
  const current = Math.min(page,pages-1);
  const shown = expanded ? visible.slice(current*5,current*5+5) : rows.slice(0,3);
  const gaps = visible.filter(r=>r.gap!==null);
  const average = gaps.length ? (gaps.reduce((s,r)=>s+r.gap,0)/gaps.length).toFixed(1):null;
  const trend = gaps.slice(0,12).reverse();
  const max = Math.max(1,...trend.map(r=>r.gap));
  function downloadPdf() {
    try {
      setExportError("");
      const selected = expanded ? visible : rows;
      if(!selected.length) return;
      const intervals=selected.filter(r=>r.gap!==null).map(r=>r.gap);
      const doc = new jsPDF();
      const ink=[67,38,56], muted=[112,85,91], peach=[249,232,222];
      const txt=(value,x,y,size=10,bold=false,color=ink)=>{doc.setFont("helvetica",bold?"bold":"normal");doc.setFontSize(size);doc.setTextColor(...color);doc.text(String(value),x,y);};
      const val=(v,unit="")=>v==null||v===""?"Not recorded":`${v}${unit}`;
      const heading=()=>{doc.setFillColor(...peach);doc.roundedRect(14,12,182,34,4,4,"F");txt("femora.",20,23,23,true);txt("MENSTRUAL HEALTH REPORT",20,33,12,true);txt("Private | Self-reported health information",20,40,9,false,muted);};
      heading();
      txt(`Generated: ${new Date().toLocaleDateString("en-GB")}`,15,54,9,false,muted);
      txt(`Recorded dates: ${format(selected.at(-1).date)} to ${format(selected[0].date)}`,15,60,9,false,muted);
      txt("01  Personal information",15,70,13,true);
      doc.setFillColor(250,245,241);doc.roundedRect(14,74,182,54,3,3,"F");
      const fields=[["Full name",val(userName)],["Age",val(summary?.age," years")],["Height",val(summary?.heightCm," cm")],["Weight",val(summary?.weightKg," kg")],["Usual period duration",val(summary?.periodDuration," days")],["Reported cycle regularity",summary?.regularCycles==null?"Not recorded":summary.regularCycles?"Regular":"Irregular"]];
      fields.forEach(([label,value],i)=>{const x=20+(i%2)*89,y=82+Math.floor(i/2)*16;txt(label,x,y,8,false,muted);doc.setFontSize(10);const lines=doc.splitTextToSize(String(value),82);txt(lines.slice(0,2).join("\n"),x,y+5,10,true);});
      txt("02  Cycle overview",15,138,13,true);
      const stats=[["Records in report",selected.length,[245,220,227]],["Average interval",intervals.length?(intervals.reduce((a,b)=>a+b,0)/intervals.length).toFixed(1)+" days":"Not enough data",[247,229,201]],["Predicted cycle",val(summary?.cycleLength," days"),[224,235,218]]];
      stats.forEach(([label,value,color],i)=>{const x=14+i*62;doc.setFillColor(...color);doc.roundedRect(x,143,58,21,3,3,"F");txt(label,x+4,150,8,false,muted);txt(value,x+4,159,11,true);});
      txt(`Latest recorded period: ${summary?.lastPeriodDate?format(summary.lastPeriodDate):"Not recorded"}`,15,172,10);
      txt(`Next estimated period: ${summary?.lastPeriodStale?"Awaiting new period log":summary?.nextPeriodDate?format(summary.nextPeriodDate):"Not available"}`,15,179,10);
      txt("03  Recorded period history",15,190,13,true);
      let y=196;
      const header=()=>{doc.setFillColor(...ink);doc.roundedRect(14,y,182,9,1,1,"F");txt("No.",19,y+6,9,true,[255,255,255]);txt("Period start date",35,y+6,9,true,[255,255,255]);txt("Recorded interval",125,y+6,9,true,[255,255,255]);y+=9;};
      const nextPage=()=>{doc.addPage();heading();txt("Recorded period history (continued)",15,55,12,true);y=60;header();};
      header();
      selected.forEach((r,i)=>{if(y+10>267)nextPage();if(i%2===0){doc.setFillColor(252,241,235);doc.rect(14,y,182,10,"F");}txt(i+1,19,y+6,10);txt(format(r.date),35,y+6,10);txt(r.gap===null?"First record":`${r.gap} days`,125,y+6,10);y+=10;});
      if(y+23>270){doc.addPage();heading();y=55;}
      doc.setFillColor(250,245,241);doc.roundedRect(14,y+4,182,19,2,2,"F");txt("Important information",19,y+10,9,true);doc.setFontSize(8);txt(doc.splitTextToSize("Intervals may include missed logs. Predictions are estimates, not contraception or a medical diagnosis. Share this private report only with people you choose.",172).join("\n"),19,y+15,8,false,muted);
      for(let i=1;i<=doc.getNumberOfPages();i++){doc.setPage(i);doc.setDrawColor(222,197,188);doc.line(14,279,196,279);txt("Femora | Confidential health report",15,285,8,false,muted);txt(`Page ${i} of ${doc.getNumberOfPages()}`,172,285,8,false,muted);}
      doc.save("femora-period-history.pdf");
    } catch {setExportError("Could not create PDF. Please try again.");}
  }
  return <section id="dash-period-history" className="dash-section" aria-label="Period history">
    <div className="dash-section-head"><h2>Period history</h2></div>
    <article className="dash-card ph-card">
      <div className="ph-head"><div><h3>Your recorded periods</h3><p>Actual start dates, not predicted dates.</p></div>{expanded && <label>Show <select value={filter} onChange={e=>{setFilter(e.target.value);setPage(0)}}><option value="all">All time</option><option value="3">Last 3 months</option><option value="6">Last 6 months</option><option value="12">Last 12 months</option>{years.map(y=><option key={y} value={`year:${y}`}>Year {y}</option>)}<option value="custom">Custom dates</option></select></label>}</div>
      {status==="loading" ? <p role="status">Loading period history...</p> : status==="error" ? <p role="alert">Could not load period history. <button className="btn btn-ghost" onClick={()=>setRetry(n=>n+1)}>Retry</button></p> : <>
      <div className="ph-stats"><div><small>Periods in range</small><strong>{visible.length}</strong></div><div><small>Average recorded interval</small><strong>{average===null?"Not enough data":`${average} days`}</strong></div><div><small>Predicted cycle length</small><strong>{summary?.cycleLength?`${summary.cycleLength} days`:"—"}</strong></div></div>
      {expanded && filter==="custom" && <div className="ph-head"><label>From <input type="date" value={from} onChange={e=>{setFrom(e.target.value);setPage(0)}}/></label><label>To <input type="date" value={to} onChange={e=>{setTo(e.target.value);setPage(0)}}/></label></div>}
      {expanded && trend.length>0 && <div className="ph-trend"><h3>Recent recorded intervals</h3>{trend.map(r=><div className="ph-bar-row" key={r.date}><span>{format(r.date)}</span><div className="ph-track"><div style={{width:`${r.gap/max*100}%`}}/></div><strong>{r.gap} days</strong></div>)}</div>}
      {visible.length===0?<p>No recorded periods in this range.</p>:<ul className="ph-list">{shown.map(r=><li key={r.date}><div><strong>{format(r.date)}</strong><small>Period started</small></div><div><strong>{r.gap===null?"First record":`${r.gap} days`}</strong><small>{r.gap===null?"":"Since previous recorded start"}</small></div></li>)}</ul>}
      <div className="ph-head"><button type="button" className="btn btn-ghost" onClick={()=>{setExpanded(v=>!v);setFilter("all");setPage(0)}}>{expanded?"Show recent only":"View full history"}</button><button type="button" className="btn btn-ghost" disabled={!(expanded?visible:rows).length} onClick={()=>{if(window.confirm("This PDF includes your name and personal health details. Download it?")) downloadPdf();}}>Download PDF {expanded?"(selected range)":"(all history)"}</button></div>
      {expanded?<div className="ph-head"><button className="btn btn-ghost" disabled={current===0} onClick={()=>setPage(current-1)}>Previous</button><span>Page {current+1} of {pages}</span><button className="btn btn-ghost" disabled={current+1>=pages} onClick={()=>setPage(current+1)}>Next</button></div>:<small>Showing {shown.length} of {rows.length} recorded periods</small>}
      {exportError && <p role="alert">{exportError}</p>}
      <p className="ph-note">Intervals may include missed logs and are not necessarily completed biological cycles. Predictions are estimates, not contraception.</p>
      </>}
    </article>
  </section>;
}
