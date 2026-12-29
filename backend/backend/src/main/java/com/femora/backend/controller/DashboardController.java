package com.femora.backend.dashboard;

import com.femora.backend.checkin.CheckInRepository;
import com.femora.backend.checkin.WellnessCheckIn;
import com.femora.backend.security.UserIdGuard;
import com.femora.backend.cycle.CycleService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;

@RestController
@RequestMapping("/api/dashboard" )
@CrossOrigin(origins = "http://localhost:5173" )
public class DashboardController {

    private final CycleService cycles;
    private final CheckInRepository checkInRepository;

    public DashboardController(
            CycleService cycles,
            CheckInRepository checkInRepository
    ) {
        this.cycles = cycles;
        this.checkInRepository = checkInRepository;
    }

    @GetMapping("/summary")
    public ResponseEntity<?> getDashboardSummary(
            @RequestParam Long userId
    ) {
        Long me=UserIdGuard.currentUserId();
        if (me==null) return ResponseEntity.status(401).build();
        if (!me.equals(userId)) return ResponseEntity.status(403).build();
        var summary=cycles.summaryFor(me).orElse(null);
        WellnessCheckIn todayCheckIn = checkInRepository
                .findByUserIdAndDate(me, LocalDate.now(ZoneId.of("Asia/Kolkata")))
                .orElse(null);

        int hydrationCups = 0;
        double sleepHours = 0;
        String mood = "";

        if (todayCheckIn != null) {
            if (todayCheckIn.getHydrationCups() != null) {
                hydrationCups = todayCheckIn.getHydrationCups();
            }

            if (todayCheckIn.getSleepHours() != null) {
                sleepHours = todayCheckIn.getSleepHours();
            }

            if (todayCheckIn.getMood() != null) {
                mood = todayCheckIn.getMood();
            }
        }

        Map<String, Object> response = new java.util.LinkedHashMap<>();
        response.put("cycleDay",summary==null ? null : summary.cycleDay());
        response.put("cycleLength",summary==null ? null : summary.cycleLength());
        response.put("phase",summary==null ? "Unconfirmed" : summary.phase());
        response.put("nextPeriodInDays",summary==null ? null : summary.daysToNextPeriod());
        response.put("fertileWindowInDays",summary==null || summary.fertileStartDate()==null ? null : summary.daysToFertileWindow());
        response.put("hydrationCups",hydrationCups);
        response.put("sleepHours",sleepHours);
        response.put("mood",mood);
        return ResponseEntity.ok(response);
    }
}
