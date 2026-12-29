package com.femora.backend.cycle;

import java.time.LocalDate;
import java.util.List;

/** Everything the dashboard needs, calculated from the profile and the logged periods. */
public record CycleSummary(
        LocalDate lastPeriodDate,
        Integer cycleLength,
        Integer periodDuration,
        Integer cycleDay,
        String phase,
        LocalDate nextPeriodDate,
        Integer daysToNextPeriod,
        LocalDate ovulationDate,
        LocalDate fertileStartDate,
        LocalDate fertileEndDate,
        int daysToFertileWindow,
        boolean inFertileWindow,
        boolean lastPeriodStale,
        Boolean regularCycles,
        Integer age,
        Double bmi,
        Double heightCm,
        Double weightKg,
        List<LocalDate> recentPeriods,
        String reminderType,
        String reminderMessage,
        String predictionStatus,
        String healthInsight,
        List<Integer> recordedIntervals,
        Integer variation,
        LocalDate windowStart, LocalDate windowEnd, int daysBeyondWindow,
        String pattern, String confidence, boolean phaseEstimateAvailable,
        boolean bleedingRecorded, boolean patternChanged, String dialMode,
        List<PeriodLog> events, Double meanErrorDays, Integer accuracyCount,
        Integer withinWindowCount, Double meanWindowDays, ForecastHistory.Stats forecastHistory, String windowBasis,
        boolean waitingToday, String timingChange
) {
}