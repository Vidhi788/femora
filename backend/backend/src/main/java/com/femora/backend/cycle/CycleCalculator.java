package com.femora.backend.cycle;

import com.femora.backend.profile.UserProfile;
import java.time.LocalDate;
import java.util.*;
import static java.time.temporal.ChronoUnit.DAYS;

public final class CycleCalculator {
    private CycleCalculator() {}

    // Chronological input. Give the last three intervals three votes each.
    static int weightedMedian(List<Integer> gaps) {
        List<Integer> votes = new ArrayList<>();
        for (int i=0; i<gaps.size(); i++) {
            int distance = gaps.size()-1-i;
            votes.addAll(Collections.nCopies(distance<3 ? 3 : distance<6 ? 2 : 1, gaps.get(i)));
        }
        votes.sort(null);
        int n = votes.size();
        return (votes.get((n-1)/2) + votes.get(n/2) + 1)/2;
    }

    public record Accuracy(Double error, int count, int hits, Double width, ForecastHistory.Stats history) {
        public Accuracy(Double error,int count,int hits,Double width) {
            this(error,count,hits,width,null);
        }
    }

    // Events are newest first. A gap marked incomplete breaks the learning window.
    public static CycleSummary calculate(UserProfile p, LocalDate today, List<PeriodLog> events, Accuracy stats) {
        return calculate(p, today, events, stats, null);
    }

    static CycleSummary calculate(UserProfile p, LocalDate today, List<PeriodLog> events,
                                  Accuracy stats, LocalDate checkedStartToday) {
        var periods = events.stream().filter(PeriodLog::isPeriod).limit(13).toList();
        var dates = periods.stream().map(PeriodLog::getStartDate).toList();
        LocalDate last = dates.isEmpty() ? null : dates.get(0);
        List<Integer> gaps = new ArrayList<>();
        for (int i=0; i+1<dates.size() && periods.get(i).consecutive; i++)
            gaps.add(0,(int)DAYS.between(dates.get(i+1),dates.get(i)));
        int n = gaps.size();
        int age = p.getAge()==null ? 0 : p.getAge();
        int limit = age>=26 && age<=41 ? 7 : 9;
        int low = age>0 && age<18 ? 21 : 24, high = age>0 && age<18 ? 45 : 38;
        Integer reported = p.getAverageCycleLength();
        boolean varies = Boolean.FALSE.equals(p.getRegularCycles());
        String context = Objects.toString(p.cycleContext,"");
        boolean paused = p.predictionPaused || context.contains("Pregnancy") || context.contains("Menopause")
                || context.contains("Postpartum") || context.contains("Before first period") || context.contains("Hormonal contraception");
        Integer day = last==null ? null : (int)DAYS.between(last,today)+1;
        boolean bleeding = last!=null && (last.equals(today) || today.equals(periods.get(0).endDate)
                || events.stream().anyMatch(e -> "CONTINUING".equals(e.bleedingType) && e.getStartDate().equals(today)));
        var durations = periods.stream().filter(l -> l.endDate!=null)
                .map(l -> (int)DAYS.between(l.getStartDate(),l.endDate)+1).limit(6).toList();
        Integer duration = p.getPeriodDuration();
        if (!durations.isEmpty()) duration = weightedMedian(reverse(durations));

        Integer variation = n<2 ? null : Collections.max(gaps)-Collections.min(gaps);
        List<Integer> sample = gaps;
        boolean changed = false;
        // Switch baseline only after four stable consecutive intervals away from the old median.
        if (n>=7) {
            var tail = gaps.subList(n-4,n);
            int baseline = weightedMedian(gaps.subList(0,n-4));
            if (Collections.max(tail)-Collections.min(tail)<=limit &&
                    Math.abs(weightedMedian(tail)-baseline)>limit) {
                sample = tail;
                changed = true;
            }
        }
        int size = sample.size();
        Integer min = size==0 ? p.cycleMinDays : Collections.min(sample);
        Integer max = size==0 ? p.cycleMaxDays : Collections.max(sample);
        boolean conflict = n>0 && n<3 && reported!=null && Math.abs(weightedMedian(gaps)-reported)>limit;
        boolean sudden = n>=3 && !changed && Math.abs(gaps.get(n-1)-weightedMedian(gaps.subList(0,n-1)))>limit;
        boolean unresolved = events.stream().anyMatch(l -> "UNSURE".equals(l.bleedingType)
                && (last==null || !l.getStartDate().isBefore(last)));
        boolean review = conflict || sudden || unresolved;
        boolean incomplete = !periods.isEmpty() && !periods.get(0).consecutive;
        // Do not silently turn a reported range into a point forecast after a single interval.
        boolean useRange = size<3 && p.cycleMinDays!=null && p.cycleMaxDays!=null &&
                !p.cycleMinDays.equals(p.cycleMaxDays) && (size==0 || varies);
        if (useRange && !incomplete) {
            if (size>0 && (min<p.cycleMinDays || max>p.cycleMaxDays)) review=true;
            min=p.cycleMinDays;
            max=p.cycleMaxDays;
        }
        if (size==0 && min==null && !varies && (periods.isEmpty() || periods.get(0).consecutive)) { min=reported; max=reported; }
        boolean wide = min!=null && max-min>limit;
        boolean variable = varies || wide || (size==0 && min!=null && !min.equals(max));
        boolean unsafe = min!=null && (min<15 || max>=90 || (duration!=null && duration>=min));
        String status = "INSUFFICIENT_HISTORY";
        String confidence = "Unavailable";
        Integer estimate = null;
        LocalDate start = null, end = null;
        if (paused) status="PAUSED";
        else if (last!=null && (review || unsafe || incomplete)) status="REVIEW";
        else if (last!=null && min!=null) {
            if (useRange
                    || (size>=3 && (wide || varies) && max-min<=14)) {
                status="RANGE_ONLY";
                confidence=useRange ? "Reported range" : "Variable";
            } else if (!wide && (!varies || (size==0 && p.cycleMinDays!=null))) {
                // On a baseline change, give the four establishing cycles equal weight.
                estimate = size==0 ? min : changed ?
                        (sample.stream().mapToInt(Integer::intValue).sum()-min-max+1)/2 : weightedMedian(sample);
                status=size>=3 ? "HISTORICAL_ESTIMATE" : size>0 ? "TENTATIVE_ESTIMATE" : "SELF_REPORTED_ESTIMATE";
                confidence=size<3 ? "Preliminary" : size>=6 && max-min<=4 ? "High consistency" : "Moderate consistency";
            } else status="VARIABLE_CYCLES";
            if (estimate!=null || status.equals("RANGE_ONLY")) {
                start=last.plusDays(min);
                end=last.plusDays(max);
            }
        } else if (varies && last!=null) status="VARIABLE_CYCLES";
        String basis="The window follows the shortest and longest recent intervals.";
        // A planning buffer, not a clinical confidence interval. Avoid extrapolating
        // old errors across a change of baseline. Never narrow observed bounds.
        if ("HISTORICAL_ESTIMATE".equals(status) && size>=4 && !changed) {
            int pad=1;
            if (stats.history()!=null && stats.history().points()>=3 && stats.error()!=null) {
                pad=Math.min(7,Math.max(1,(int)Math.ceil(stats.error())));
                basis="The window includes recent variation and a buffer of "+pad+
                    (pad==1?" day":" days")+" based on past average error (rounded up, capped at 7 days).";
            } else basis="The window includes recent variation and at least one day either side of the central estimate.";
            start=last.plusDays(Math.min(min,estimate-pad));
            end=last.plusDays(Math.max(max,estimate+pad));
        }
        LocalDate next=estimate==null ? null : last.plusDays(estimate);
        Integer remaining=next==null ? null : (int)DAYS.between(today,next);
        int beyond=end==null ? 0 : Math.max(0,(int)DAYS.between(end,today));
        boolean shortGap=min!=null && min<low, longGap=max!=null && max>high;
        String pattern = min==null ? (varies ? "Variable" : "Learning") :
                shortGap && longGap ? "Short and long intervals" : shortGap ? "Short intervals" :
                longGap ? "Long intervals" : variable ? "Variable intervals" : size<3 ? "Learning" : "Consistent intervals";
        boolean waiting = beyond > 0 && last.equals(checkedStartToday);
        String timingChange = null;
        if (sudden && !paused && !unresolved && !unsafe && !incomplete && day < 91) {
            int previous = weightedMedian(gaps.subList(0, n-1));
            timingChange = "Your latest cycle lasted " + gaps.get(n-1) + " days. Your previous cycles were typically "
                    + previous + " days. This change makes the next start harder to estimate. "
                    + "Log your next period so Femora can reassess the pattern.";
        }
        String insight = last==null ? "Log a period start when you know the date." :
                timingChange!=null ? timingChange :
                review || incomplete ? "Check your dates for missing periods or unexpected bleeding before relying on a forecast." :
                changed ? "Your last four cycles suggest a change. The estimate uses this recent pattern." :
                variable ? "Timing varies. A previous range cannot guarantee when your next period will start." :
                size<3 ? "Add earlier consecutive starts to improve your estimate." :
                "Based on your recent recorded start dates.";
        if (last==null && unsafe) {
            pattern="Check cycle length";
            insight="Check the days between period starts in Settings. Bleeding duration is a separate field.";
        } else if (shortGap || longGap || unsafe || changed || sudden || (duration!=null && duration>8))
            insight+=" Discuss unusual timing or prolonged bleeding with a healthcare professional.";
        if (age<18) insight="Cycle timing can vary during adolescence. "+insight;
        if (context.contains("Breastfeeding") || context.contains("Perimenopause"))
            insight="Life stage can affect timing. "+insight;
        if (paused) insight="Period estimates and scheduled reminders are paused. You can still record bleeding.";
        if (context.contains("Menopause") && !events.isEmpty())
            insight+=" If you have bleeding after menopause, contact a healthcare professional.";
        if (!paused && day!=null && day>=91)
            insight="No start recorded for 90 days or more. Check missing entries. If periods stopped and you are not pregnant or breastfeeding, contact a healthcare professional.";
        if (events.stream().anyMatch(e -> !e.isPeriod() && !"CONTINUING".equals(e.bleedingType)
                && (last==null || !e.getStartDate().isBefore(last))))
            insight+=" Have bleeding between periods checked. Seek urgent care for unusual bleeding with abdominal pain after a missed period.";
        boolean phases = status.equals("HISTORICAL_ESTIMATE") && !shortGap && !longGap && !changed &&
                age>=18 && age<=45 && context.isBlank() && duration!=null && duration>=1 && duration<=8 &&
                day<=estimate && !bleeding && !unresolved && beyond==0;
        if (last!=null && periods.get(0).endDate!=null && duration!=null && day<=duration) phases=false;
        // A reported duration can suggest ongoing menstruation without estimating ovulation.
        boolean withinDuration = !paused && !review && !unsafe && !incomplete && last!=null
                && duration!=null && duration>=1 && duration<=8 && day<=duration
                && periods.get(0).endDate==null && events.stream().noneMatch(e -> !e.isPeriod()
                    && e.getStartDate().isAfter(last));
        if (phases && day<=duration && !withinDuration) phases=false;
        String phase = (bleeding || withinDuration) ? "Menstrual" : !phases ? "Unconfirmed" :
                day<estimate-14 ? "Follicular" : day==estimate-14 ? "Ovulation" : "Luteal";
        String mode = paused ? "PAUSED" : last==null ? "EMPTY" : bleeding ? "MENSTRUAL" :
                beyond>0 ? "OVERDUE" : estimate==null ? (variable ? "VARIABLE" : "LEARNING") :
                size<3 ? "PRELIMINARY" : "PREDICTED";
        Double h=p.getHeightCm(), w=p.getWeightKg();
        Double bmi=h!=null && w!=null && h>0 ? Math.round(w/Math.pow(h/100,2)*10)/10.0 : null;
        return new CycleSummary(last,estimate,duration,day,phase,next,remaining,null,null,null,-1,false,beyond>0,
                p.getRegularCycles(),p.getAge(),bmi,h,w,dates,beyond>0 && !waiting?"log":null,
                beyond>0 && !waiting?"Has your period started? Check for missing entries.":null,status,insight,gaps,variation,
                start,end,beyond,pattern,confidence,phases,bleeding,changed || review,mode,events,
                stats.error(),stats.count(),stats.hits(),stats.width(),stats.history(),basis,waiting,timingChange);
    }

    private static List<Integer> reverse(List<Integer> values) {
        var result = new ArrayList<>(values);
        Collections.reverse(result);
        return result;
    }
}
