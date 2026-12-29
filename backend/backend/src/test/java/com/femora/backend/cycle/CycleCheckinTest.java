package com.femora.backend.cycle;

import com.femora.backend.profile.UserProfile;
import com.femora.backend.profile.UserProfileRepository;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest
@Transactional
class CycleCheckinTest {
    @Autowired JdbcTemplate db;

    @Test void dailyCheckinIsScopedToAccountAndStart() {
        // A connection-local table shadows the real table for the duration of this test.
        db.execute("CREATE TEMPORARY TABLE cycle_checkins (user_id BIGINT PRIMARY KEY, start_date DATE NOT NULL, checked_on DATE NOT NULL)");
        try {
            var profiles = mock(UserProfileRepository.class);
            var logs = mock(PeriodLogRepository.class);
            var profile = new UserProfile();
            profile.setAge(28);
            var today = LocalDate.now(ZoneId.of("Asia/Kolkata"));
            var start = today.minusDays(41);
            for (long id : List.of(-101L,-102L)) {
                when(profiles.findByUserId(id)).thenReturn(Optional.of(profile));
                when(logs.findByUserIdOrderByStartDateDesc(id)).thenReturn(
                    List.of(0,28,56,84).stream().map(n -> new PeriodLog(id,start.minusDays(n))).toList());
            }
            var service = new CycleService(profiles,logs,db);
            assertTrue(service.markWaiting(-101L,start.minusDays(1),today).isEmpty());
            assertTrue(service.markWaiting(-101L,start,today.minusDays(1)).isEmpty());
            assertTrue(service.markWaiting(-101L,start,today).orElseThrow().waitingToday());
            var fresh = new CycleService(profiles,logs,db);
            var result = fresh.summaryFor(-101L).orElseThrow();
            assertTrue(result.waitingToday());
            assertEquals(42,result.cycleDay());
            assertEquals(13,result.daysBeyondWindow());
            assertNull(result.reminderMessage());
            assertFalse(fresh.summaryFor(-102L).orElseThrow().waitingToday());
            assertTrue(fresh.markWaiting(-101L,start,today).orElseThrow().waitingToday());
            assertEquals(1, db.queryForObject("SELECT COUNT(*) FROM cycle_checkins", Integer.class));
            db.update("UPDATE cycle_checkins SET checked_on=?", today.minusDays(1));
            assertFalse(fresh.summaryFor(-101L).orElseThrow().waitingToday());
            fresh.markWaiting(-101L,start,today);
            when(logs.findByUserIdOrderByStartDateDesc(-101L)).thenReturn(List.of(new PeriodLog(-101L,today)));
            assertFalse(fresh.summaryFor(-101L).orElseThrow().waitingToday());
            assertTrue(fresh.markWaiting(-101L,today,today).isEmpty());
            fresh.clearWaiting(-101L);
            assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM cycle_checkins",Integer.class));
        } finally {
            db.execute("DROP TEMPORARY TABLE cycle_checkins");
        }
    }
}
