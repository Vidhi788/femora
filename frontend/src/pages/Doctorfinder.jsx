import { useEffect, useMemo, useState } from "react";
import { latLng } from "leaflet";
import { ArrowLeft, Globe, LocateFixed, MapPin, Navigation, Phone, Pill, Search, Stethoscope } from "lucide-react";
import HospitalMap from "./Hospitalmap.jsx";
import "../styles/pcos.css";
import "../styles/doctors.css";

const API_BASE = import.meta.env.VITE_API_URL || "http://localhost:8080";
const HOSPITALS_URL = `${API_BASE}/api/hospitals`;

const telHref = (phone) => `tel:${phone.replace(/[^\d+]/g, "")}`;
const place = (h) => [h.name, h.area, h.city].filter(Boolean).join(", ");
const contactSearchUrl = (h) =>
  `https://www.google.com/search?q=${encodeURIComponent(`${h.name} ${h.city || ""} phone`)}`;

// Live (OpenStreetMap) results have exact coordinates. Saved ones are found by name.
const directionsUrl = (h) => {
  const dest = h.source === "osm" && h.latitude != null ? `${h.latitude},${h.longitude}` : place(h);
  return `https://www.google.com/maps/dir/?api=1&destination=${encodeURIComponent(dest)}`;
};

function DoctorFinder({ onBack }) {
  const [pharmacies, setPharmacies] = useState(false);
  const [lastSearch, setLastSearch] = useState(null);
  const [query, setQuery] = useState("");
  const [all, setAll] = useState(null);
  const [only, setOnly] = useState(false);
  const [comparison, setComparison] = useState(null);
  const [options, setOptions] = useState([]);
  const [active, setActive] = useState(-1);
  const [typing, setTyping] = useState(false);
  const [selected, setSelected] = useState(null);
  const [center, setCenter] = useState(null);
  const [focus, setFocus] = useState(null);
  const [mode, setMode] = useState("text"); // "text" or "gps"
  const [placeName, setPlaceName] = useState("");
  const [notice, setNotice] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const fromDevice = mode === "gps" || !!comparison;
  const matches = useMemo(() => all?.filter(h => h.womenHealthMatch) ?? [], [all]);
  const results = useMemo(() => {
    const list = only ? matches : all;
    if (!list) return null;
    const measured = list.map(h => {
      const km = comparison
        ? h.latitude != null && h.longitude != null
          ? latLng(comparison).distanceTo([h.latitude, h.longitude]) / 1000 : null
        : h.distanceKm;
      const distance = km == null ? null : km < 0.05 ? "Under 0.1 km" : `${km.toFixed(1)} km`;
      return { ...h, km, distanceLabel: distance && `${distance} from ${fromDevice ? "your location" : "search point"}` };
    });
    if (comparison) measured.sort((a,b) => (a.km ?? Infinity) - (b.km ?? Infinity));
    return measured;
  }, [all, only, matches, comparison, fromDevice]);

  useEffect(() => {
    if (!typing || busy || query.trim().length < 3) return;
    const controller = new AbortController();
    const timer = setTimeout(async () => {
      try {
        const params = new URLSearchParams({ q: query.trim(), countrycode: "IN", lang: "en", limit: "8" });
        const res = await fetch("https://photon.komoot.io/api/?" + params, {
          signal: controller.signal, referrerPolicy: "no-referrer", credentials: "omit"
        });
        if (!res.ok) return;
        const found = new Map();
        const features = (await res.json()).features;
        const cityMatch = ({ properties: p }) => ["city", "town"].includes(p.type)
          && p.name?.toLowerCase() === query.split(",")[0].trim().toLowerCase();
        features.sort((a,b) => Number(cityMatch(b)) - Number(cityMatch(a)));
        for (const item of features) {
          const [lng, lat] = item.geometry.coordinates;
          const { name, street, district, city, county, state, postcode } = item.properties;
          const kind = { city: "City", town: "Town", county: "District", district: "District" }[item.properties.type];
          const label = [...new Set([name, street, district, city || county, state, postcode].filter(Boolean))].join(", ")
            + (kind ? " (" + kind + ")" : "");
          if (label && Number.isFinite(lat) && Number.isFinite(lng) && !found.has(label))
            found.set(label, { label, lat, lng });
        }
        if (!controller.signal.aborted) setOptions([...found.values()].slice(0, 5));
      } catch {
        // Keep manual search available when suggestions fail.
      }
    }, 450);
    return () => { clearTimeout(timer); controller.abort(); };
  }, [query, typing, busy]);

  function closeOptions() {
    setTyping(false);
    setOptions([]);
    setActive(-1);
  }

  function choose(option) {
    setSelected(option);
    setQuery(option.label);
    run({ lat: option.lat, lng: option.lng }, "text", option.label);
  }

  function switchCategory(next) {
    if (next === pharmacies) return;
    setPharmacies(next);
    setError("");
    if (lastSearch) run(lastSearch.params, lastSearch.mode, lastSearch.label, next);
    else {
      setAll(null);
      setNotice("");
      setOnly(false);
    }
  }

  async function run(params, nextMode, label = "", pharmacySearch = pharmacies) {
    setComparison(null);
    setLastSearch({ params, mode: nextMode, label });
    closeOptions();
    setFocus(null);
    setAll(null);
    setOnly(false);
    setNotice("");
    setBusy(true);
    setError("");
    try {
      const res = await fetch(`${HOSPITALS_URL}?${new URLSearchParams(pharmacySearch ? { ...params, pharmacies: true } : params)}`);
      const data = await res.json().catch(() => null);
      if (!res.ok) throw new Error(data?.message || "Could not load nearby places.");

      const listings = data.results ?? [];
      setAll(pharmacySearch ? listings.filter(h => h.type === "Pharmacy") : listings);
      setCenter(data.centerLat != null ? { lat: data.centerLat, lng: data.centerLng } : null);
      setPlaceName(label || data.place || params.q || "");
      setNotice(data.notice || "");
      setMode(nextMode);
    } catch (e) {
      setError(e instanceof TypeError ? "Check that the backend is running." : e.message);
    } finally {
      setBusy(false);
    }
  }

  function onSubmit(event) {
    event.preventDefault();
    if (!query.trim()) {
      setError("Type your area, city or pincode, or use your location.");
      return;
    }
    if (selected) choose(selected);
    else run({ q: query.trim() }, "text");
  }

  function useMyLocation(compare = false) {
    if (!navigator.geolocation) {
      setError("Your browser can't share your location. Please type your area instead.");
      return;
    }
    setBusy(true);
    setError("");
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        const point = { lat: pos.coords.latitude, lng: pos.coords.longitude };
        if (compare) {
          setComparison(point);
          setFocus(null);
          setBusy(false);
        } else run(point, "gps");
      },
      () => {
        setBusy(false);
        setError("We couldn't get your location. Allow location access, or type your area instead.");
      },
      { timeout: 10000 }
    );
  }

  // A counter (not Date.now) so the same pin can be focused again on every click.
  function showOnMap(h) {
    setFocus((prev) => ({ id: h.id, n: (prev?.n ?? 0) + 1 }));
    document.getElementById("doc-map")?.scrollIntoView({ behavior: "smooth", block: "center" });
  }

  const hasPins = results?.some((h) => h.latitude != null);

  return (
    <div className="pcos-page">
      <div className="pcos-wrap doc-wide">
        <div className="doc-toolbar">
        <button type="button" className="pcos-back" onClick={onBack}>
          <ArrowLeft size={16} aria-hidden="true" /> Back to dashboard
        </button>

        <p className="doc-emergency" role="note">
          <Phone size={15} aria-hidden="true" /> <a href="tel:108">Ambulance 108</a>
          <span aria-hidden="true">·</span> <a href="tel:112">Emergency 112</a>
        </p>
        </div>
        <header className="pcos-head">
          <h1>Find a doctor</h1>
          <p>
            Search an area or use your location to find nearby care.
          </p>
        </header>

        <div className="doc-search-panel">
        <div className="doc-filters" role="group" aria-label="Find nearby">
          <button className="doc-btn" disabled={busy} aria-pressed={!pharmacies} onClick={() => switchCategory(false)}>
            <Stethoscope size={16} /> Hospitals and clinics
          </button>
          <button className="doc-btn" disabled={busy} aria-pressed={pharmacies} onClick={() => switchCategory(true)}>
            <Pill size={16} /> Pharmacies only
          </button>
        </div>
        <form className="doc-form" onSubmit={onSubmit}>
          <div className="doc-field">
            <Search size={17} aria-hidden="true" />
            <input
              type="search"
              placeholder="Area, city or pincode, e.g. Koregaon Park, Pune"
              aria-label="Your area, city or pincode"
              value={query}
              role="combobox" autoComplete="off" aria-autocomplete="list"
              aria-expanded={options.length > 0} aria-controls="doc-options"
              aria-activedescendant={active >= 0 ? "doc-option-" + active : undefined}
              disabled={busy}
              onBlur={closeOptions}
              onFocus={() => { if (!selected) setTyping(true); }}
              onChange={(e) => {
                setLastSearch(null);
                setQuery(e.target.value);
                setSelected(null);
                setOptions([]);
                setActive(-1);
                setTyping(true);
              }}
              onKeyDown={e => {
                if (e.key === "Escape") { e.preventDefault(); closeOptions(); }
                if (!options.length) return;
                if (e.key === "ArrowDown" || e.key === "ArrowUp") {
                  e.preventDefault();
                  const n = options.length;
                  setActive(e.key === "ArrowDown" ? (active + 1) % n : active <= 0 ? n - 1 : active - 1);
                }
                if (e.key === "Enter" && active >= 0) {
                  e.preventDefault();
                  choose(options[active]);
                }
              }}
            />
            <ul id="doc-options" role="listbox" aria-label="Place suggestions" hidden={!options.length}>
              {options.map((option, i) => (
                <li key={option.label} id={"doc-option-" + i} role="option" aria-selected={active === i}
                  onMouseDown={e => e.preventDefault()} onClick={() => choose(option)}>
                  <MapPin size={16} aria-hidden="true" /> {option.label}
                </li>
              ))}
            </ul>
          </div>
          <button type="submit" className="btn btn-primary" disabled={busy}>
            {busy ? "Searching..." : "Search"}
          </button>
          <button type="button" className="btn btn-ghost doc-locate" onClick={() => useMyLocation()} disabled={busy}>
            <LocateFixed size={16} aria-hidden="true" /> Use my location
          </button>
        </form>
        <p className="doc-note">For suggestions, Photon receives your search after 3 characters. Enter only a locality, city or PIN code.</p>
        </div>

        {error ? (
          <p className="pcos-error" role="alert">
            {error}
          </p>
        ) : null}

        {notice ? <p className="doc-notice">{notice}</p> : null}

        {results ? (
          <section aria-label="Results" aria-live="polite">
            <div className="doc-summary">
            <p className="doc-count">
              {results.length
                ? `${results.length} ${results.length === 1 ? "place" : "places"} ${
                    mode === "gps" ? "near you" : `near ${placeName || query.trim()}`
                  }`
                : "No places found."}
            </p>

            {pharmacies && center && (
              <a className="doc-btn" target="_blank" rel="noopener noreferrer"
                href={`https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(`pharmacies near ${center.lat},${center.lng}`)}`}>
                Search this area for pharmacies on Google Maps
              </a>
            )}
            {!pharmacies && all.length > 0 && <>
              <div className="doc-filters">
                <button className="doc-btn" aria-pressed={!only} onClick={() => setOnly(false)}>All results ({all.length})</button>
                <button className="doc-btn" aria-pressed={only} onClick={() => setOnly(true)}>Women’s health ({matches.length})</button>
              </div>
            </>}
            </div>
            {(center || hasPins) && (
              <div className="doc-origin">
                <div>
                  <div className="doc-legend">
                    {center && mode === "text" && <span><i className="doc-dot" /> Search point</span>}
                    {fromDevice && <span><i className="doc-dot device" /> Your location</span>}
                    <span><i className="doc-dot facility" /> {pharmacies ? "Pharmacies" : "Hospitals and clinics"}</span>
                  </div>
                  <p>Straight-line distances from {fromDevice ? "your location" : "the search point"}. Select Directions for road distances.</p>
                </div>
                {mode === "text" && hasPins && (
                  <button className="doc-btn" disabled={busy} onClick={() => comparison ? setComparison(null) : useMyLocation(true)}>
                    <LocateFixed size={16} /> {comparison ? "Use search point again" : "Calculate distance from my location"}
                  </button>
                )}
              </div>
            )}
            {hasPins || center ? (
              <div className="doc-map-wrap">
                <HospitalMap results={results} center={mode === "text" ? center : null}
                  device={mode === "gps" ? center : comparison} focus={focus} />
              </div>
            ) : null}

            {!pharmacies && all.length > 0 && <p className="doc-note doc-match-note">Women’s health matches use names and listed specialties. Call to confirm available services.</p>}
            {!results.length ? (
              <p className="doc-empty">{only ? "No specialty matches. Select All results to check other hospitals." : "Try a nearby city, a pincode, or your location."}</p>
            ) : null}

            <div className="doc-list">
              {results.map((h) => (
                <article key={h.id} className="doc-card">
                  <div className="doc-top">
                    <span className="doc-icon" aria-hidden="true">
                      {pharmacies ? <Pill size={20} /> : <Stethoscope size={20} />}
                    </span>
                    <div className="doc-title">
                      <h2>{h.name}</h2>
                      <p>
                        {h.type}
                        {pharmacies ? "" : h.womenHealthMatch ? " · Women’s health match" : " · Women’s services unconfirmed"}
                        {h.specialties ? ` · ${h.specialties}` : ""}
                      </p>
                    </div>
                  </div>
                  {h.distanceLabel && <span className="doc-dist">{h.distanceLabel}</span>}

                  <p className="doc-addr">
                    <MapPin size={14} aria-hidden="true" />
                    {[h.address, h.area, h.city].filter(Boolean).join(", ") || "Address not listed"}
                  </p>

                  <div className="doc-actions">
                    {h.phone ? (
                      <a className="doc-btn is-main" href={telHref(h.phone)}>
                        <Phone size={15} aria-hidden="true" /> Call {h.phone}
                      </a>
                    ) : (
                      <a
                        className="doc-btn is-main"
                        href={contactSearchUrl(h)}
                        target="_blank"
                        rel="noopener noreferrer"
                      >
                        <Phone size={15} aria-hidden="true" /> Find phone on Google
                      </a>
                    )}
                    {h.website ? (
                      <a className="doc-btn" href={h.website} target="_blank" rel="noopener noreferrer">
                        <Globe size={15} aria-hidden="true" /> Visit website
                      </a>
                    ) : null}
                    <a className="doc-btn" href={directionsUrl(h)} target="_blank" rel="noopener noreferrer">
                      <Navigation size={15} aria-hidden="true" /> Directions
                    </a>
                    {h.latitude != null ? (
                      <button type="button" className="doc-btn" onClick={() => showOnMap(h)}>
                        <MapPin size={15} aria-hidden="true" /> Show on map
                      </button>
                    ) : null}
                  </div>
                </article>
              ))}
            </div>
          </section>
        ) : null}

        {pharmacies ? (
          <p className="doc-note">Pharmacies are listed nearest first using OpenStreetMap data. Some shops may be missing. Call to confirm opening hours and stock.</p>
        ) : <>
        <p className="doc-note">
          Appointments are booked directly with the hospital, by phone or on its website. Femora does not book
          appointments. Please call to confirm timings and availability.
        </p>
        <p className="doc-note">
          Some hospital phone numbers may be incorrect or out of date.
        </p>
        </>}
        <p className="pcos-foot">Femora is an academic healthcare project. It does not provide a medical diagnosis.</p>
      </div>
    </div>
  );
}

export default DoctorFinder;
