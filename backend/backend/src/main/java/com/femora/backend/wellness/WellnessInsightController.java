package com.femora.backend.wellness;

import com.femora.backend.security.UserIdGuard;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/wellness")
public class WellnessInsightController {

    private final WellnessInsightService insightService;

    public WellnessInsightController(
            WellnessInsightService insightService) {

        this.insightService = insightService;
    }

    @GetMapping("/insights")
    public List<WellnessInsightResponse> getInsights() {

        Long userId = UserIdGuard.currentUserId();

        if (userId == null) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication required"
            );
        }

        return insightService.getInsights(userId);
    }
}