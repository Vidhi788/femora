package com.femora.backend.cycle;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import com.femora.backend.security.UserIdGuard;

@RestController
@RequestMapping("/api/cycle")
public class CycleSummaryController {

    private final CycleService cycleService;

    public CycleSummaryController(CycleService cycleService) {
        this.cycleService = cycleService;
    }

    @GetMapping("/summary")
    public ResponseEntity<?> summary(@RequestParam(required = false) Long userId) {
        Long me = UserIdGuard.currentUserId();
        if (me == null) return ResponseEntity.status(401).build();
        if (userId != null && !me.equals(userId)) return ResponseEntity.status(403).build();
        return cycleService.summaryFor(me)
                .<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(404).body(Map.of("message", "Profile not found")));
    }
}