package com.femora.backend.cycle;

import com.femora.backend.profile.UserProfileRepository;
import com.femora.backend.security.UserIdGuard;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

@RestController
@RequestMapping("/api/cycle")
public class PeriodHistoryController {
    private final PeriodLogRepository logs;
    private final UserProfileRepository profiles;
    public PeriodHistoryController(PeriodLogRepository logs, UserProfileRepository profiles) {
        this.logs = logs;
        this.profiles = profiles;
    }
    @GetMapping("/history")
    public ResponseEntity<?> history() {
        Long me = UserIdGuard.currentUserId();
        if (me == null) return ResponseEntity.status(401).build();
        TreeSet<LocalDate> dates = new TreeSet<>(Comparator.reverseOrder());
        logs.findByUserIdOrderByStartDateDesc(me).forEach(log -> dates.add(log.getStartDate()));
        if (dates.isEmpty()) profiles.findByUserId(me).ifPresent(p -> {
            if (p.getLastPeriodDate() != null) dates.add(p.getLastPeriodDate());
        });
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Kolkata"));
        dates.removeIf(date -> date.isAfter(today));
        return ResponseEntity.ok(List.copyOf(dates));
    }
}
