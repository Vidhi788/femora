import { useState } from "react";
import { buildPhases } from "../utils/cycleUtils.js";
import "./adaptiveCycle.css";

export default function CycleDial({summary:s, display, periodText, windowText, onLog, onEdit}) {
  const [selectedPhase,setSelectedPhase] = useState(null);
  const show = s.phaseEstimateAvailable;
  const phases = show ? buildPhases(s.cycleLength,s.periodDuration) : buildPhases();
  const selected = phases.find(item=>item.name===selectedPhase);
  const active = s.phase==="Menstrual" ? "Menstrual" : show ? s.phase : "";
  const day = s.cycleDay;
  const progress = s.cycleLength ? Math.min(1,(day-0.5)/s.cycleLength)*360 : 0;
  const degrees = n=>360*n/s.cycleLength;
  const ring = show ? `conic-gradient(#db788a 0 ${degrees(s.periodDuration)}deg,
      #e8b48e 0 ${degrees(s.cycleLength-15)}deg,#91beb0 0 ${degrees(s.cycleLength-14)}deg,#b28aa8 0)` :
    s.bleedingRecorded ? "#db788a" : s.lastPeriodStale ? "var(--cy-line)" :
    progress ? `conic-gradient(from 0deg, #e8a383, var(--cy-rose) ${progress*0.55}deg, #ae7097 ${progress}deg,var(--cy-line) 0)` :
    "linear-gradient(145deg,var(--cy-rose),var(--cy-line) 62%,#b28aa8)";
  const heading = s.dialMode==="PAUSED" ? "Paused" : !day ? "Start here" :
    `Day ${day}`;
  const label = s.dialMode==="PAUSED" ? "Tracking only" : !day ? "Add a period" :
    s.lastPeriodStale ? "Since last start" : s.bleedingRecorded ? "Period logged" :
    active ? `Est. ${active}` : s.cycleLength ? "Cycle progress" : "Since last start";
  const togglePhase = name=>setSelectedPhase(old=>old===name?null:name);
  const latest=s.events.find(e=>e.bleedingType==="PERIOD");
  return (<div className="femora-cycle-tracker cy">
    <div className="cy-dial" style={{background:ring}}>
      {progress>0 && !s.lastPeriodStale && <div className="cy-ticks" aria-hidden="true"/>}
      <div className="cy-face"><small>{label}</small><strong>{heading}</strong>
        {day && <span>{periodText}</span>}</div>
      {progress>0 && !s.lastPeriodStale && <i style={{transform:`rotate(${progress}deg)`}}/>}
    </div>
    <div className="cy-readout">
      <strong>{display.title}{s.phaseEstimateAvailable && " · "+s.confidence}</strong>
      <small>{display.detail}</small>
      {s.nextPeriodDate && s.windowStart!==s.windowEnd && !s.lastPeriodStale &&
        <span>Central estimate · {new Date(s.nextPeriodDate+"T00:00:00").toLocaleDateString(undefined,{day:"numeric",month:"long"})}</span>}
      {s.windowStart && !s.lastPeriodStale && <span>{s.confidence==="Reported range" ? "Reported timing" : "Estimated timing"} · {windowText}</span>}
      {s.recordedIntervals.length>0 && <small>Recent intervals · {s.recordedIntervals.join(" / ")} days</small>}
      <div className="cy-row">
        <button type="button" onClick={onLog}>{day ? "Log bleeding" : "Add start date"}</button>
        {latest && !latest.endDate && <button type="button" onClick={()=>onEdit(latest)}>Add end date</button>}
      </div>
    </div>
      {/* CLICKABLE PHASE BUTTONS */}

      <div className="femora-phase-grid" style={{ width: "100%", gridTemplateColumns: "repeat(2, minmax(0, 1fr))" }}>
        {phases.map((item) => (
          <button
            key={item.name}
            type="button"
            className={[
              "femora-phase-button",
              item.name === active
                ? "is-current"
                : "",
              selectedPhase === item.name
                ? "is-selected"
                : "",
            ].join(" ")}
            style={{
              "--phase-color": item.color,
            }}
            onClick={() => togglePhase(item.name)}
            aria-expanded={
              selectedPhase === item.name
            }
          >
            <span className="femora-phase-dot" />

            <span className="femora-phase-name">
              {item.name}
            </span>

            <span
              className="femora-phase-arrow"
              aria-hidden="true"
            >
              {selectedPhase === item.name
                ? "−"
                : "+"}
            </span>
          </button>
        ))}
      </div>

      {/* SHOW ONLY SELECTED PHASE DESCRIPTION */}

      {selected ? (
        <div
          className="femora-phase-details"
          style={{
            "--phase-color": selected.color,
          }}
        >
          <div className="femora-phase-details-header">
            <strong>{selected.name} phase</strong>

            <button
              type="button"
              className="femora-phase-close"
              onClick={() => setSelectedPhase(null)}
              aria-label="Close phase details"
            >
              ×
            </button>
          </div>

          <span className="femora-phase-range">
            {show ? "Illustrative · "+selected.range : "Learn about your cycle"}
          </span>

          <h4>{selected.title}</h4>

          <p>{selected.description}</p>

          {selected.name === active && (
            <span className="femora-phase-active">
              {s.bleedingRecorded ? "Reported bleeding" : "Illustrative phase"}
            </span>
          )}

          <p className="femora-cycle-disclaimer">
            Phase dates are illustrative estimates; ovulation is not confirmed. They should not
            be used as a method of contraception.
          </p>
        </div>
      ) : (
        <p className="femora-phase-hint">
          Explore each phase · Calendar dates cannot confirm ovulation or guide contraception.
        </p>
      )}

    </div>
  );
}
