package com.femora.backend.checkin;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;

@Service
public class WellnessService {

    private final CheckInRepository repository;

    private static final ZoneId ZONE =
            ZoneId.of("Asia/Kolkata");

    private static final Set<String> ALLOWED_MOODS =
            Set.of(
                    "calm",
                    "bright",
                    "tired",
                    "thoughtful",
                    "energized"
            );

    public WellnessService(CheckInRepository repository) {
        this.repository = repository;
    }

    public record WellnessResponse(
            LocalDate date,
            String mood,
            Integer hydrationCups,
            Double sleepHours,
            int hydrationGoal
    ) {
    }

    private LocalDate today() {
        return LocalDate.now(ZONE);
    }

    private WellnessResponse toResponse(
            WellnessCheckIn checkIn
    ) {
        return new WellnessResponse(
                checkIn.getDate(),
                checkIn.getMood(),
                checkIn.getHydrationCups(),
                checkIn.getSleepHours(),
                8
        );
    }

    @Transactional(readOnly = true)
    public WellnessResponse getToday(Long userId) {

        LocalDate date = today();

        return repository
                .findByUserIdAndDate(userId, date)
                .map(this::toResponse)
                .orElseGet(() ->
                        new WellnessResponse(
                                date,
                                null,
                                null,
                                null,
                                8
                        )
                );
    }

    @Transactional
    public WellnessResponse updateToday(
            Long userId,
            String mood,
            Integer hydrationCups,
            Double sleepHours
    ) {

        if (mood == null &&
                hydrationCups == null &&
                sleepHours == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Provide at least one wellness value"
            );
        }

        if (hydrationCups != null &&
                (hydrationCups < 0 || hydrationCups > 40)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Hydration must be between 0 and 40 cups"
            );
        }

        if (sleepHours != null &&
                (!Double.isFinite(sleepHours) ||
                        sleepHours < 0 ||
                        sleepHours > 24)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Sleep must be between 0 and 24 hours"
            );
        }

        if (mood != null) {

            mood = mood.trim().toLowerCase(
                    java.util.Locale.ROOT
            );

            if (!ALLOWED_MOODS.contains(mood)) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Invalid mood"
                );
            }
        }

        LocalDate date = today();

        WellnessCheckIn checkIn = repository
                .findByUserIdAndDate(userId, date)
                .orElseGet(WellnessCheckIn::new);

        checkIn.setUserId(userId);
        checkIn.setDate(date);

        // Update only the fields provided.

        if (mood != null) {
            checkIn.setMood(mood);
        }

        if (hydrationCups != null) {
            checkIn.setHydrationCups(hydrationCups);
        }

        if (sleepHours != null) {
            checkIn.setSleepHours(sleepHours);
        }

        return toResponse(repository.save(checkIn));
    }

    @Transactional(readOnly = true)
    public List<WellnessResponse> getWeeklyHistory(
            Long userId
    ) {

        LocalDate endDate = today();

        LocalDate startDate = endDate.minusDays(6);

        return repository
                .findByUserIdAndDateBetweenOrderByDateAsc(
                        userId,
                        startDate,
                        endDate
                )
                .stream()
                .map(this::toResponse)
                .toList();
    }
}