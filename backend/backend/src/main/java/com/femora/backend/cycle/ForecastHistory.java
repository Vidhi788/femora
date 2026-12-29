package com.femora.backend.cycle;

import java.time.LocalDate;
import java.util.*;
import static java.time.temporal.ChronoUnit.DAYS;

/** Compare only the first prospective estimate per cycle with the next confirmed start. */
public final class ForecastHistory {
    private ForecastHistory() {}
    public record Observation(LocalDate start, String kind, LocalDate predicted,
                              LocalDate from, LocalDate to, LocalDate actual, boolean complete) {}
    public record Stats(int windows, int hits, int points, Double meanError, Double meanWidth,
                        int skipped, int missing, List<Observation> recent) {}

    static Stats summarize(List<Observation> rows) {
        int hits=0, windows=0, points=0, skipped=0, missing=0;
        double error=0, width=0;
        for (var r:rows) {
            if (!r.complete()) { missing++; continue; }
            if (r.from()==null || r.to()==null) { skipped++; continue; }
            windows++;
            width+=DAYS.between(r.from(),r.to())+1;
            if (!r.actual().isBefore(r.from()) && !r.actual().isAfter(r.to())) hits++;
            if (r.predicted()!=null) {
                points++;
                error+=Math.abs(DAYS.between(r.predicted(),r.actual()));
            }
        }
        return new Stats(windows,hits,points,points==0?null:error/points,windows==0?null:width/windows,
                skipped,missing,rows.stream().limit(12).toList());
    }
}
