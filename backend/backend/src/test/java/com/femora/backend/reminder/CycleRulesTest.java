package com.femora.backend.reminder;

import com.femora.backend.cycle.*;
import com.femora.backend.profile.UserProfile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.time.LocalDate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class CycleRulesTest {
    final LocalDate last = LocalDate.of(2026,12,1);
    final UserProfile p = new UserProfile();
    final List<PeriodLog> logs = new ArrayList<>();
    final ReminderSettings settings = new ReminderSettings();

    CycleRulesTest() {
        p.setAge(30);
        p.setPeriodDuration(5);
        settings.setEnabled(true);
        settings.setConsentAt(last.atStartOfDay());
        settings.preferences="UPCOMING,CHECKIN,WINDOW,CHANGE";
    }

    CycleSummary summary(int elapsed) {
        return CycleCalculator.calculate(p,last.plusDays(elapsed),logs,new CycleCalculator.Accuracy(null,0,0,null));
    }

    void history(int... gaps) {
        logs.clear();
        var date=last;
        logs.add(new PeriodLog(1L,date));
        for(int i=gaps.length-1;i>=0;i--) {
            date=date.minusDays(gaps[i]);
            logs.add(new PeriodLog(1L,date));
        }
    }

    @Test void longCycleAndMissingEntryHaveDifferentGuidance() {
        history(28,28,28,56);
        var actual = summary(5);
        assertEquals("REVIEW",actual.predictionStatus());
        assertNull(actual.nextPeriodDate());
        assertTrue(actual.timingChange().contains("56 days"));
        assertTrue(actual.timingChange().contains("28 days"));
        assertFalse(actual.healthInsight().contains("missing"));
        logs.get(0).consecutive=false;
        assertNull(summary(5).timingChange());
        assertTrue(summary(5).healthInsight().contains("missing"));
    }

    @Test void newUser() {
        assertNull(summary(0).nextPeriodDate());
        history();
        assertNull(summary(21).cycleLength());
        assertEquals("Menstrual",summary(0).phase());
        p.setAverageCycleLength(40);
        assertEquals(last.plusDays(40),summary(3).nextPeriodDate());
        assertNull(ReminderService.due(settings,summary(38),last.plusDays(38)));
        settings.preferences+=","+"PRELIMINARY";
        assertEquals("UPCOMING",ReminderService.due(settings,summary(38),last.plusDays(38)));
        p.setRegularCycles(false);
        assertNull(summary(2).nextPeriodDate());
        p.cycleMinDays=25; p.cycleMaxDays=45;
        assertEquals(last.plusDays(45),summary(5).windowEnd());
        assertNull(summary(5).nextPeriodDate());
    }

    @ParameterizedTest @ValueSource(ints={15,18,20,21,24,28,35,38,40,45,60})
    void consistentCycles(int length) {
        history(length,length,length);
        assertEquals(length,summary(1).cycleLength());
        assertEquals("UPCOMING",ReminderService.due(settings,summary(length-2),last.plusDays(length-2)));
        assertFalse(summary(length).lastPeriodStale());
        assertEquals(1,summary(length+1).daysBeyondWindow());
        assertEquals(length>=24 && length<=38,summary(2).phaseEstimateAvailable());
    }

    @Test void rangeAndReminderBoundaries() {
        history(27,29,28);
        assertEquals(28,summary(26).cycleLength());
        assertEquals("UPCOMING",ReminderService.due(settings,summary(25),last.plusDays(25)));
        assertEquals("WINDOW",ReminderService.due(settings,summary(27),last.plusDays(27)));
        assertFalse(summary(29).lastPeriodStale());
        assertEquals("LATE",ReminderService.due(settings,summary(30),last.plusDays(30)));
        assertEquals("FOLLOWUP",ReminderService.due(settings,summary(36),last.plusDays(36)));
        settings.setConsentAt(null);
        assertNull(ReminderService.due(settings,summary(25),last.plusDays(25)));
    }

    @Test void partialAndUncertainHistory() {
        history(28);
        assertEquals("TENTATIVE_ESTIMATE",summary(2).predictionStatus());
        history(29,28);
        assertEquals(29,summary(2).cycleLength());
        history(20,50);
        assertNull(summary(1).windowEnd());
        history(28,29,28,60);
        assertTrue(summary(3).patternChanged());
        assertNull(summary(3).cycleLength());
        history(28,29,28,45,42,44,43);
        assertEquals(44,summary(2).cycleLength());
        logs.get(0).consecutive=false;
        assertNull(summary(2).cycleLength());
    }

    @Test void pauseAndSpotting() {
        history(28,28,28);
        var event=new PeriodLog(1L,last.plusDays(5));
        event.bleedingType="SPOTTING";
        logs.add(0,event);
        assertEquals(last,summary(6).lastPeriodDate());
        p.cycleContext="Pregnancy";
        assertNull(summary(26).windowStart());
        assertNull(ReminderService.due(settings,summary(90),last.plusDays(90)));
        p.cycleContext="";
        assertEquals("ABSENCE",ReminderService.due(settings,summary(90),last.plusDays(90)));
    }

    @Test void variableTimingDoesNotTriggerLateEmail() {
        p.setRegularCycles(false);
        history(25,32,29,30);
        assertEquals("RANGE_ONLY",summary(3).predictionStatus());
        assertNull(summary(3).nextPeriodDate());
        assertEquals("UPCOMING",ReminderService.due(settings,summary(23),last.plusDays(23)));
        assertNull(ReminderService.due(settings,summary(33),last.plusDays(33)));
        history(18,45,29,65,23,50);
        assertNull(summary(4).windowStart());
    }

    @Test void missingLogAndConflict() {
        history(40);
        p.setAverageCycleLength(28);
        assertEquals("REVIEW",summary(2).predictionStatus());
        logs.get(0).consecutive=false;
        assertNull(summary(2).nextPeriodDate());
        assertNull(ReminderService.due(settings,summary(26),last.plusDays(26)));
    }

    @Test void sameMonthAndLeapYear() {
        var date=LocalDate.of(2024,1,1);
        logs.add(new PeriodLog(1L,date.plusDays(28)));
        logs.add(new PeriodLog(1L,date));
        var stats=new CycleCalculator.Accuracy(null,0,0,null);
        assertEquals(28,CycleCalculator.calculate(p,date.plusDays(28),logs,stats).cycleLength());
        logs.clear();
        logs.add(new PeriodLog(1L,LocalDate.of(2024,2,1)));
        p.setAverageCycleLength(28);
        assertEquals(LocalDate.of(2024,2,29),CycleCalculator.calculate(p,LocalDate.of(2024,2,2),logs,stats).nextPeriodDate());
    }

    @Test void loggedEndAndLongAbsence() {
        history(28,28,28);
        logs.get(0).endDate=last.plusDays(3);
        assertEquals(4,summary(6).periodDuration());
        assertTrue(summary(3).bleedingRecorded());
        history(90,90,90);
        assertNull(summary(5).cycleLength());
        assertTrue(summary(90).healthInsight().contains("90 days"));
    }

    @Test void earlyBleedingEstimateDoesNotInventOtherPhases() {
        history();
        assertEquals("Menstrual",summary(2).phase());
        assertFalse(summary(2).phaseEstimateAvailable());
        assertFalse(summary(2).bleedingRecorded());
        assertEquals("Unconfirmed",summary(5).phase());
        logs.get(0).endDate=last.plusDays(1);
        assertEquals("Unconfirmed",summary(2).phase());
        p.predictionPaused=true;
        assertEquals("PAUSED",summary(2).dialMode());
    }

    @Test void avoidShortIntervalClaimWithoutDates() {
        p.setAverageCycleLength(5);
        assertEquals("Check cycle length",summary(1).pattern());
        assertNull(summary(1).cycleLength());
    }

    @Test void historySupportsIllustrationsOnlyWithDuration() {
        history(28,28,28);
        assertEquals("Follicular",summary(8).phase());
        assertEquals("Ovulation",summary(13).phase());
        assertEquals("Luteal",summary(21).phase());
        p.setPeriodDuration(null);
        assertEquals("Unconfirmed",summary(21).phase());
        assertFalse(summary(21).phaseEstimateAvailable());
    }

    @Test void extraOptionsRequireTheirParentAlerts() {
        settings.preferences="CHECKIN,PRELIMINARY,CALENDAR";
        assertFalse(settings.wants("PRELIMINARY"));
        assertFalse(settings.wants("CALENDAR"));
        history(28);
        assertNull(ReminderService.due(settings,summary(29),last.plusDays(29)));
        settings.preferences="WINDOW,PRELIMINARY,CALENDAR";
        assertTrue(settings.wants("PRELIMINARY"));
        assertFalse(settings.wants("CALENDAR"));
        settings.preferences="UPCOMING,PRELIMINARY,CALENDAR";
        assertTrue(settings.wants("PRELIMINARY"));
        assertTrue(settings.wants("CALENDAR"));
    }

    @Test void plannedTimeUsesActualCronAndNeverRollsToAnotherDate() {
        var cron = org.springframework.scheduling.support.CronExpression.parse("0 0 9-20 * * *");
        var now = last.atTime(10,14).atZone(java.time.ZoneId.of("Asia/Kolkata"));
        assertEquals(now.withHour(11).withMinute(0),ReminderService.nextRun(cron,now,last));
        assertEquals(9,ReminderService.nextRun(cron,now,last.plusDays(1)).getHour());
        assertNull(ReminderService.nextRun(cron,now.withHour(20),last));
        assertNull(ReminderService.nextRun(cron,now,last.minusDays(1)));
        assertNull(ReminderService.nextRun(null,now,last));
    }

    @Test void previewAndDeliveryUseTheSamePersonalizedCopy() {
        history();
        p.setAverageCycleLength(30);
        var message=ReminderService.dateMessage(summary(28),2,"Alex Smith");
        assertTrue(message.contains("Hi Alex,"));
        assertTrue(message.contains("in 2 days (31 Dec 2026)"));
        assertTrue(message.contains("preliminary"));
        assertTrue(message.contains("30-day"));
        history(27,28,29);
        var opening=ReminderService.dateMessage(summary(27),0,null);
        assertTrue(opening.contains("today (28 Dec 2026 to 30 Dec 2026)"));
        assertFalse(opening.contains("preliminary"));
    }
}
