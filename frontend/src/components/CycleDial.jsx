import { useState } from "react";

import {
  CYCLE_LENGTH,
  DEFAULT_PERIOD_DURATION,
  buildPhases,
  phaseForDay,
} from "../utils/cycleUtils.js";

function polar(center, radius, day, cycleLength) {
  const angle =
    ((day - 1) / cycleLength) * 360 - 90;

  const radians = (angle * Math.PI) / 180;

  return {
    x: center + radius * Math.cos(radians),
    y: center + radius * Math.sin(radians),
  };
}

function arcPath(
  center,
  radius,
  fromDay,
  toDay,
  cycleLength
) {
  const start = polar(
    center, radius, fromDay, cycleLength
  );

  const end = polar(
    center, radius, toDay, cycleLength
  );

  const sweep =
    ((toDay - fromDay) / cycleLength) * 360;

  const largeArc = sweep > 180 ? 1 : 0;

  return [
    `M ${start.x.toFixed(2)} ${start.y.toFixed(2)}`,
    `A ${radius} ${radius} 0 ${largeArc} 1 ${end.x.toFixed(2)} ${end.y.toFixed(2)}`,
  ].join(" ");
}

function CycleDial({
  day = 1,
  cycleLength = CYCLE_LENGTH,
  periodDuration = DEFAULT_PERIOD_DURATION,
  daysToNextPeriod = null,
  phase = null,
  stale = false,
  size = 270,
}) {
  const [selectedPhase, setSelectedPhase] =
    useState(null);

  const view = 280;
  const center = view / 2;
  const ringRadius = 113;

  const phases = buildPhases(
    cycleLength,
    periodDuration
  );

  const today =
    phases.find((item) => item.name === phase) ||
    phaseForDay(day, cycleLength, periodDuration);

  const selected = phases.find(
    (item) => item.name === selectedPhase
  );

  const marker = polar(
    center,
    ringRadius,
    day + 0.5,
    cycleLength
  );

  function togglePhase(name) {
    setSelectedPhase((previous) =>
      previous === name ? null : name
    );
  }

  return (
    <div className="femora-cycle-tracker">

      {/* CIRCULAR TRACKER */}

      <div
        className="femora-cycle-ring"
        style={{
          width: Math.min(size, 240),
          maxWidth: "100%",
        }}
        role="img"
        aria-label={stale ? (daysToNextPeriod === 0 ? "Period expected today" : `${Math.abs(daysToNextPeriod)} days late`) : `Estimated cycle day ${day} of ${cycleLength}, ${today.name} phase`}
      >
        <svg
          viewBox={`0 0 ${view} ${view}`}
          aria-hidden="true"
        >
          <circle
            cx={center}
            cy={center}
            r={ringRadius}
            fill="none"
            stroke="rgba(124, 95, 114, 0.10)"
            strokeWidth="23"
          />

          {/* Colored cycle segments */}

          {phases.map((item) => (
            <path
              key={item.name}
              d={arcPath(
                center,
                ringRadius,
                item.from + 0.08,
                item.to + 0.92,
                cycleLength
              )}
              fill="none"
              stroke={item.color}
              strokeWidth="23"
              strokeLinecap="butt"
            />
          ))}

          {/* Dynamic daily dots */}

          {Array.from(
            { length: cycleLength },
            (_, index) => {
              const point = polar(
                center,
                ringRadius,
                index + 1.5,
                cycleLength
              );

              return (
                <circle
                  key={index}
                  cx={point.x}
                  cy={point.y}
                  r="2"
                  fill="white"
                  opacity="0.8"
                />
              );
            }
          )}

          {/* Current day marker */}

          {!stale && <circle
            cx={marker.x}
            cy={marker.y}
            r="11"
            fill={today.color}
            opacity="0.35"
          />}

          {!stale && <circle
            cx={marker.x}
            cy={marker.y}
            r="7"
            fill={today.color}
            stroke="white"
            strokeWidth="3"
          />}
        </svg>

        {/* Countdown inside the circle */}

        <div className="femora-cycle-center">
          <span
            className="femora-cycle-current-phase"
            style={{ color: stale ? "inherit" : today.color }}
          >
            {stale ? (daysToNextPeriod === 0 ? "Expected today" : "Late period") : `${today.name} phase`}
          </span>

          <span className="femora-cycle-countdown">
            {stale ? Math.abs(daysToNextPeriod ?? 0) : daysToNextPeriod ?? "—"}
          </span>

          <span className="femora-cycle-countdown-label">
            {stale
              ? (daysToNextPeriod === 0 ? "Due today" : (Math.abs(daysToNextPeriod) === 1 ? "Day late" : "Days late"))
              : "Days until period"}
          </span>

          <span className="femora-cycle-estimate">
            Estimated prediction
          </span>
        </div>
      </div>

      {/* CLICKABLE PHASE BUTTONS */}

      <div className="femora-phase-grid">
        {phases.map((item) => (
          <button
            key={item.name}
            type="button"
            className={[
              "femora-phase-button",
              !stale && item.name === today.name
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
            {selected.range}
          </span>

          <h4>{selected.title}</h4>

          <p>{selected.description}</p>

          {!stale && selected.name === today.name && (
            <span className="femora-phase-active">
              Estimated current phase
            </span>
          )}

          <p className="femora-cycle-disclaimer">
            Phase dates are estimates and should not
            be used as a method of contraception.
          </p>
        </div>
      ) : (
        <p className="femora-phase-hint">
          Select a phase to learn more
        </p>
      )}

      {stale && (
        <p className="femora-cycle-disclaimer">
          If your period has started, log its start date. Otherwise, log it when it starts.
        </p>
      )}

    </div>
  );
}

export default CycleDial;