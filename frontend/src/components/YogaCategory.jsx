import { useState } from "react";
import ChakraStage from "./ChakraStage.jsx";
import { CHAKRAS, chakraOf } from "./chakras.js";
import {
  useYogaPoses,
  filterByChakra,
  splitSteps,
} from "../hooks/useYogaPoses.js";

import rose from "../assets/poses-0.png";
import twist from "../assets/supine-twist.png";
import green from "../assets/poses-1.png";
import aqua from "../assets/poses-2.png";

// Each studio sheet has three rows of three images. Match by name, never database order.
const photos = {
  "Child's Pose": [rose, 0],
  "Reclined Butterfly": [rose, 1],
  "Supine Twist": [twist, 0],
  "Cat-Cow": [rose, 7, 3],
  "Supported Fish": [rose, 4],
  "Easy Pose with Eye Palming": [rose, 5],
  "Corpse Pose": [rose, 6],
  "Garland Pose": [green, 0],
  "Bound Angle": [green, 1],
  "Boat Pose": [green, 2],
  "Cobra Pose": [green, 3],
  "Bridge Pose": [green, 4],
  "Alternate Nostril Breathing": [green, 5],
  "Seated Meditation": [green, 6],
  "Mountain Pose": [aqua, 0],
  "Happy Baby": [aqua, 1],
  "Seated Forward Fold": [aqua, 2],
  "Cow Face Arms": [aqua, 8],
  "Cooling Breath": [aqua, 4],
  "Bee Breath": [aqua, 5],
  "Legs Up the Wall": [aqua, 6],
};

function PosePhoto({ name }) {
  if (!photos[name]) return null;
  const [sheet, ...tiles] = photos[name];
  return (
    <span className="pose-photos">
      {tiles.map((tile, index) => (
        <span key={tile} className="pose-photo" role="img"
          aria-label={tiles.length === 1 ? name : index ? "Cat pose" : "Cow pose"}
          style={{
            backgroundImage: `url(${sheet})`,
            backgroundSize: sheet === twist ? "cover" : undefined,
            backgroundPosition: `${(tile % 3) * 50}% ${Math.floor(tile / 3) * 50}%`,
          }} />
      ))}
    </span>
  );
}

export default function YogaCategory({
  category,
  theme,
  title,
  subtitle,
  onNavigate,
}) {
  const { poses, loading, error } = useYogaPoses(category);

  const [chakra, setChakra] = useState("");
  const [flippedId, setFlippedId] = useState(null);


  // Filter tabs
  const tabs = [
    <button
      key="all"
      type="button"
      className={chakra === "" ? "yc-tab on" : "yc-tab"}
      onClick={function () {
        setChakra("");
      }}
    >
      All
    </button>,
  ];

  // Root to Crown
  for (let i = CHAKRAS.length - 1; i >= 0; i--) {
    const c = CHAKRAS[i];

    tabs.push(
      <button
        key={c.key}
        type="button"
        className={chakra === c.key ? "yc-tab on" : "yc-tab"}
        onClick={function () {
          setChakra(c.key);
        }}
      >
        <span
          className="yc-dot"
          style={{ background: c.color }}
        ></span>

        {c.name}
      </button>
    );
  }

  const shown = filterByChakra(poses, chakra);

  const cards = shown.map(p => {
    const c = chakraOf(p.chakra);
    const flipped = flippedId === p.id;
    return (
      <article className={flipped ? "pose-card flipped" : "pose-card"} key={p.id}>
        <div className="pose-front" aria-hidden={flipped}>
          <PosePhoto name={p.name} />
          <span className="pose-copy">
            <span className="pose-meta">
              {c && <><span className="yc-dot" style={{ background: c.color }} />{c.name} &middot; </>}
              {p.durationMinutes} min
            </span>
            <strong className="yoga-serif">{p.name}</strong>
            <em>{p.sanskritName}</em>
            <span>{p.benefit}</span>
            <span className="pose-toggle">View steps</span>
          </span>
        </div>
        <div className="pose-guide" id={`steps-${p.id}`} aria-hidden={!flipped}>
          <strong className="yoga-serif">{p.name}</strong>
          <ol>{splitSteps(p.steps).map((step, i) => <li key={i}>{step}</li>)}</ol>
          <p><b>Breathing</b> &middot; {p.breathing}</p>
          <p className="pose-caution">{p.caution}</p>
          <span className="pose-toggle">Back to pose</span>
        </div>
        <button type="button" className="pose-flip" aria-expanded={flipped}
          aria-controls={`steps-${p.id}`}
          aria-label={`${flipped ? "Back to pose" : "View steps"} for ${p.name}`}
          onClick={() => setFlippedId(flipped ? null : p.id)} />
      </article>
    );
  });

  return (
    <div className={"yoga-page pose-page theme-" + theme}>

      <ChakraStage />

      <div className="yoga-content">

        {/* BACK BUTTON */}
        <button
          type="button"
          className="yoga-back"
          onClick={function () {
            onNavigate("yoga");
          }}
        >
          Back to yoga
        </button>

        {/* HEADER */}
        <header className="yc-head">

          <h1 className="yoga-serif">
            {title}
          </h1>

          <p>
            {subtitle}
          </p>

          {/* CHAKRA TABS */}
          <div className="yc-tabs">
            {tabs}
          </div>

        </header>

        {/* LOADING */}
        {loading ? (
          <p>
            Loading poses...
          </p>
        ) : null}

        {/* ERROR */}
        {error ? (
          <p className="yoga-error">
            {error}
          </p>
        ) : null}

        {/* CARDS */}
        <div className="pose-grid">
          {cards}
        </div>

        {/* NOTE */}
        <p className="yoga-note">
          Move at your own pace. Stop if anything hurts, and never force a pose.
        </p>

      </div>
    </div>
  );
}
