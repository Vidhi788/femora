package com.femora.backend.cycle;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.time.LocalDate;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import com.femora.backend.security.UserIdGuard;

@RestController
@RequestMapping("/api/cycle")
public class CycleSummaryController {

    private final CycleService cycleService;

    public CycleSummaryController(CycleService cycleService) {
        this.cycleService = cycleService;
    }

    public record WaitingRequest(LocalDate lastPeriodDate, LocalDate day) {}

    @PostMapping("/not-yet")
    public ResponseEntity<?> notYet(@RequestBody WaitingRequest request) {
        Long me = UserIdGuard.currentUserId();
        if (me == null) return ResponseEntity.status(401).build();
        return cycleService.markWaiting(me, request.lastPeriodDate(), request.day())
                .<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(409).body(Map.of(
                        "message", "Your cycle or date has changed. Refresh and check your latest dates.")));
    }

    @GetMapping("/summary")
    public ResponseEntity<?> summary(@RequestParam(required = false) Long userId) {
        Long me = UserIdGuard.currentUserId();
        if (me == null) return ResponseEntity.status(401).build();
        if (userId != null && !me.equals(userId)) return ResponseEntity.status(403).build();
        var summary = cycleService.summaryFor(me);
        summary.ifPresent(s -> cycleService.capture(me,s));
        return summary
                .<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(404).body(Map.of("message", "Profile not found")));
    }
}