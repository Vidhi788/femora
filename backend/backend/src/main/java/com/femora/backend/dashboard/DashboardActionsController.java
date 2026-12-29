package com.femora.backend.dashboard;

import com.femora.backend.checkin.WellnessService;
import com.femora.backend.security.UserIdGuard;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "http://localhost:5173")
public class DashboardActionsController {

    private final WellnessService wellnessService;

    public DashboardActionsController(
            WellnessService wellnessService
    ) {
        this.wellnessService = wellnessService;
    }

    public record CheckInRequest(
            Long userId,
            String mood,
            Integer hydrationCups,
            Double sleepHours
    ) {
    }

    private Long authenticatedUserId() {

        Long userId = UserIdGuard.currentUserId();

        if (userId == null) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Please log in"
            );
        }

        return userId;
    }

    // Retrieve today's wellness data

    @GetMapping("/checkins/today")
    public ResponseEntity<WellnessService.WellnessResponse>
    getTodayCheckIn() {

        Long userId = authenticatedUserId();

        return ResponseEntity.ok(
                wellnessService.getToday(userId)
        );
    }

    // Save or update today's wellness data

    @PostMapping("/checkins")
    public ResponseEntity<?> saveCheckIn(
            @RequestBody CheckInRequest request
    ) {

        Long userId = authenticatedUserId();

        if (request.userId() != null &&
                !userId.equals(request.userId())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You can only use your own account"
            );
        }

        WellnessService.WellnessResponse saved =
                wellnessService.updateToday(
                        userId,
                        request.mood(),
                        request.hydrationCups(),
                        request.sleepHours()
                );

        return ResponseEntity.ok(Map.of(
                "message", "Today's check-in saved",
                "data", saved
        ));
    }

    // Retrieve the last seven days

    @GetMapping("/checkins/history")
    public ResponseEntity<List<WellnessService.WellnessResponse>>
    getCheckInHistory() {

        Long userId = authenticatedUserId();

        return ResponseEntity.ok(
                wellnessService.getWeeklyHistory(userId)
        );
    }
}