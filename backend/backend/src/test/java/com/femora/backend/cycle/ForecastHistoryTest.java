package com.femora.backend.cycle;

import com.femora.backend.profile.UserProfile;
import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ForecastHistoryTest {
    final LocalDate d=LocalDate.of(2026,10,1);
    ForecastHistory.Observation observation(Integer days, boolean complete) {
        return new ForecastHistory.Observation(d,days==null?"RANGE_ONLY":"HISTORICAL_ESTIMATE",
                days==null?null:d.plusDays(days),d.plusDays(27),d.plusDays(31),d.plusDays(30),complete);
    }
    @Test void separateDenominators() {
        var range=observation(null,true);
        var withheld=new ForecastHistory.Observation(d,"REVIEW",null,null,null,d.plusDays(30),true);
        var h=ForecastHistory.summarize(List.of(range,observation(27,true),observation(29,false),withheld));
        assertEquals(2,h.windows());
        assertEquals(2,h.hits());
        assertEquals(1,h.points());
        assertEquals(3.0,h.meanError());
        assertEquals(5.0,h.meanWidth());
        assertEquals(1,h.skipped());
        assertEquals(1,h.missing());
        assertNull(ForecastHistory.summarize(List.of(range)).meanError());
    }
    @Test void widensUsingObservedError() {
        var h=ForecastHistory.summarize(Collections.nCopies(3,observation(27,true)));
        var p=new UserProfile();
        p.setAge(30);
        var logs=new ArrayList<PeriodLog>();
        for(int i=0;i<5;i++)logs.add(new PeriodLog(1L,d.minusDays(i*28)));
        var result=CycleCalculator.calculate(p,d,logs,new CycleCalculator.Accuracy(h.meanError(),3,3,h.meanWidth(),h));
        assertEquals(d.plusDays(28),result.nextPeriodDate());
        assertEquals(d.plusDays(25),result.windowStart());
        assertEquals(d.plusDays(31),result.windowEnd());
    }
}
