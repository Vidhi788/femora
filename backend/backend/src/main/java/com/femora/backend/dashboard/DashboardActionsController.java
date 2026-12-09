package com.femora.backend.dashboard;

import com.femora.backend.checkin.WellnessService;
import com.femora.backend.cycle.CycleRecord;
import com.femora.backend.cycle.CycleRepository;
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

    private final CycleRepository cycleRepository;
    private final WellnessService wellnessService;

    public DashboardActionsController(
            CycleRepository cycleRepository,
            WellnessService wellnessService
    ) {
        this.cycleRepository = cycleRepository;
        this.wellnessService = wellnessService;
    }

    public record CycleRequest(
            Long userId,
            LocalDate startDate,
            Integer cycleLength
    ) {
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

    // Existing cycle functionality

    @PostMapping("/cycle/start")
    public ResponseEntity<?> startCycle(
            @RequestBody CycleRequest request
    ) {

        Long userId = authenticatedUserId();

        if (request.startDate() == null) {

            return ResponseEntity
                    .badRequest()
                    .body(Map.of(
                            "message",
                            "startDate is required"
                    ));
        }

        if (request.userId() != null &&
                !userId.equals(request.userId())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You can only use your own account"
            );
        }

        int cycleLength = request.cycleLength() == null
                ? 28
                : request.cycleLength();

        CycleRecord cycle = new CycleRecord(
                userId,
                request.startDate(),
                cycleLength
        );

        CycleRecord savedCycle =
                cycleRepository.save(cycle);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(Map.of(
                        "id", savedCycle.getId(),
                        "message", "Cycle started successfully"
                ));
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