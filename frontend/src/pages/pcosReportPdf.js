import { jsPDF } from "jspdf";
import { answerRows, labels, summaries, reportSections } from "./pcosReport.js";
export function download(r) {
  if (
    !window.confirm(
      "This PDF contains sensitive health information. Download it?",
    )
  )
    return;
  buildPdf(r).save(
    "femora-pcos-" + (r.createdAt?.slice(0, 10) || "assessment") + ".pdf",
  );
}
export function buildPdf(r) {
  const doc = new jsPDF({ unit: "mm", format: "a4" }),
    left = 18,
    width = 174,
    bottom = 273;
  const ink = [54, 43, 54],
    plum = [108, 67, 101],
    muted = [105, 94, 105],
    pale = [247, 239, 246];
  let y = 0;
  const clean = (v) =>
    String(v ?? "")
      .replace(/[–—]/g, "-")
      .replace(/[‘’]/g, "'")
      .replace(/[“”]/g, '"');
  function header() {
    doc.setFillColor(...plum);
    doc.rect(0, 0, 210, 29, "F");
    doc.setTextColor(255, 255, 255);
    doc.setFont("helvetica", "bold");
    doc.setFontSize(19);
    doc.text("FEMORA", left, 13);
    doc.setFont("helvetica", "normal");
    doc.setFontSize(10);
    doc.text("PCOS assessment | Confidential health summary", left, 21);
    y = 39;
  }
  function ensure(h) {
    if (y + h > bottom) {
      doc.addPage();
      header();
    }
  }
  function text(
    value,
    { size = 11, bold = false, color = ink, indent = 0 } = {},
  ) {
    doc.setFont("helvetica", bold ? "bold" : "normal");
    doc.setFontSize(size);
    doc.setTextColor(...color);
    const lines = doc.splitTextToSize(clean(value), width - indent);
    const step = size * 0.42 + 0.9;
    for (const line of lines) {
      ensure(step);
      doc.setFont("helvetica", bold ? "bold" : "normal");
      doc.setFontSize(size);
      doc.setTextColor(...color);
      doc.text(line, left + indent, y);
      y += step;
    }
    y += 1;
  }
  function section(title) {
    ensure(23);
    y += 4;
    doc.setFillColor(...pale);
    doc.roundedRect(left, y - 5, width, 10, 2, 2, "F");
    doc.setFont("helvetica", "bold");
    doc.setFontSize(12);
    doc.setTextColor(...plum);
    doc.text(title, left + 4, y + 1);
    y += 12;
  }
  header();
  const { stats, source, groups } = reportSections(r);
  const accent =
    {
      STRONG_MATCH: [157, 54, 83],
      SOME_MATCH: [143, 85, 22],
      FEW_MATCH: [34, 103, 83],
      URGENT: [154, 38, 38],
    }[r.level] || plum;
  text(
    "Recorded  " +
      (r.createdAt?.replace("T", " ").slice(0, 16) || "Date unavailable"),
    { size: 10, color: muted },
  );
  text(labels[r.level] || r.level || "Assessment", {
    size: 17,
    bold: true,
    color: accent,
  });
  if (summaries[r.level]) text(summaries[r.level], { size: 10 });
  if (r.level === "URGENT")
    text(
      "Seek emergency care now. Call 112 in India or your local emergency number.",
      { bold: true, color: accent },
    );
  if (stats.length) {
    y += 3;
    const cell = width / stats.length;
    stats.forEach(([label, value], i) => {
      const x = left + i * cell;
      doc.setFillColor(...pale);
      doc.roundedRect(x, y - 4, cell - 2, 19, 2, 2, "F");
      doc.setFont("helvetica", "normal");
      doc.setFontSize(9);
      doc.setTextColor(...muted);
      doc.text(label, x + 4, y + 2);
      doc.setFont("helvetica", "bold");
      doc.setFontSize(12);
      doc.setTextColor(...ink);
      doc.text(clean(value), x + 4, y + 10);
    });
    y += 21;
    text(source, { size: 9, color: muted });
  }
  for (const [title, items] of groups) {
    ensure(19);
    text(title, { size: 11, bold: true, color: plum });
    text(items.join("  /  "), { size: 10 });
  }
  if (r.nextSteps?.length && r.level !== "URGENT") {
    section("Next steps");
    r.nextSteps.forEach((v, i) => text(i + 1 + ".  " + v, { size: 10 }));
  }
  if (!r.findings)
    text("Only the original answers were saved for this older check.", {
      color: muted,
    });
  text(
    "This summary describes reported symptoms. It cannot confirm or rule out PCOS or estimate your chance of having it.",
    { color: muted, size: 9 },
  );
  if (r.level !== "URGENT") {
    doc.addPage();
    header();
    if (r.findings?.length) {
      section("How to interpret your answers");
      r.findings.forEach((v) => text("-  " + v, { size: 9.5 }));
    }
  }
  section("Recorded answers and cycle details");
  for (const [k, v] of answerRows(r.answers)) {
    doc.setFont("helvetica", "normal");
    doc.setFontSize(9.5);
    const lines = doc.splitTextToSize(clean(v), 95);
    const height = lines.length * 4 + 2.5;
    ensure(height + 2);
    doc.setFontSize(9.5);
    doc.setFont("helvetica", "bold");
    doc.setTextColor(...plum);
    doc.text(clean(k), left, y);
    doc.setFont("helvetica", "normal");
    doc.setTextColor(...ink);
    doc.text(lines, left + 76, y);
    y += height;
    doc.setDrawColor(230, 220, 229);
    doc.line(left, y - 4.5, left + width, y - 4.5);
  }
  const pages = doc.getNumberOfPages();
  for (let i = 1; i <= pages; i++) {
    doc.setPage(i);
    doc.setDrawColor(220, 207, 219);
    doc.line(left, 282, 192, 282);
    doc.setFont("helvetica", "normal");
    doc.setFontSize(9);
    doc.setTextColor(...muted);
    doc.text("Private health information | Femora", left, 288);
    doc.text(`${i} / ${pages}`, 192, 288, { align: "right" });
  }
  return doc;
}
