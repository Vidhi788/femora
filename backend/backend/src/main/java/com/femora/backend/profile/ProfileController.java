
package com.femora.backend.profile;

import com.femora.backend.cycle.PeriodLog;
import com.femora.backend.cycle.PeriodLogRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Map;
import com.femora.backend.security.UserIdGuard;

@RestController
@RequestMapping("/api/profile")
@CrossOrigin(origins = "http://localhost:5173")
public class ProfileController {

    private final UserProfileRepository profileRepository;
    private final PeriodLogRepository periodLogRepository;

    public ProfileController(
            UserProfileRepository profileRepository,
            PeriodLogRepository periodLogRepository
    ) {
        this.profileRepository = profileRepository;
        this.periodLogRepository = periodLogRepository;
    }

    @GetMapping
    public ResponseEntity<?> getProfile(
            @RequestParam Long userId
    ) {
        Long me = UserIdGuard.currentUserId();
        if (me == null) return ResponseEntity.status(401).build();
        if (!me.equals(userId)) return ResponseEntity.status(403).build();
        return profileRepository
                .findByUserId(userId)
                .<ResponseEntity<?>>map(profile ->
                        ResponseEntity.ok(profile)
                )
                .orElseGet(() ->
                        ResponseEntity
                                .status(HttpStatus.NOT_FOUND)
                                .body(Map.of(
                                        "message",
                                        "Profile not completed"
                                ))
                );
    }

    @PostMapping
    @Transactional
    public ResponseEntity<?> saveProfile(
            @RequestBody UserProfile profile
    ) {
        Long me = UserIdGuard.currentUserId();
        if (me == null) return ResponseEntity.status(401).build();
        if (!me.equals(profile.getUserId())) return ResponseEntity.status(403).build();
        String invalid = validate(profile);
        if (invalid != null) return ResponseEntity.badRequest().body(Map.of("message", invalid));
        if (profileRepository.findByUserId(me).isPresent()) return ResponseEntity.status(409).body(Map.of("message", "Profile already exists"));
        var dates = new java.util.ArrayList<LocalDate>();
        if (profile.getLastPeriodDate() != null) dates.add(profile.getLastPeriodDate());
        if (profile.previousStarts != null) {
            for (var date : profile.previousStarts) {
                if (dates.isEmpty() || date == null || !date.isBefore(dates.get(dates.size()-1)) || dates.size() >= 13)
                    return ResponseEntity.badRequest().body(Map.of("message", "Enter up to 13 different starts, newest first."));
                dates.add(date);
            }
        }
        UserProfile savedProfile =
                profileRepository.save(profile);
        for (var date : dates) {
            var log = new PeriodLog(me, date);
            log.consecutive = profile.consecutive;
            periodLogRepository.save(log);
        }

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(Map.of(
                        "message",
                        "Profile saved successfully",
                        "profileId",
                        savedProfile.getId()
                ));
    }

    @PutMapping
    @Transactional
    public ResponseEntity<?> updateProfile(
            @RequestBody UserProfile profile
    ) {
        Long me = UserIdGuard.currentUserId();
        if (me == null) return ResponseEntity.status(401).build();
        if (!me.equals(profile.getUserId())) return ResponseEntity.status(403).build();
        if (profile.getLastPeriodDate() != null && profile.getLastPeriodDate().isAfter(LocalDate.now(java.time.ZoneId.of("Asia/Kolkata")))) return ResponseEntity.badRequest().body(Map.of("message", "Period date cannot be in the future"));
        String invalid = validate(profile);
        if (invalid != null) return ResponseEntity.badRequest().body(Map.of("message", invalid));
        if (profile.getUserId() == null) {
            return ResponseEntity
                    .badRequest()
                    .body(Map.of(
                            "message",
                            "userId is required"
                    ));
        }

        UserProfile existingProfile =
                profileRepository
                        .findByUserId(profile.getUserId())
                        .orElse(new UserProfile());

        existingProfile.setUserId(profile.getUserId());
        existingProfile.setAge(profile.getAge());
        existingProfile.setHeightCm(profile.getHeightCm());
        existingProfile.setWeightKg(profile.getWeightKg());

        // Update the latest period date correctly
        if (profile.getLastPeriodDate() != null) {
            var date = profile.getLastPeriodDate();
            var logs = periodLogRepository.findByUserIdOrderByStartDateDesc(me);
            var latest = logs.stream().filter(PeriodLog::isPeriod).findFirst().orElse(null);
            if (logs.stream().anyMatch(l -> l != latest && (date.equals(l.getStartDate())
                    || (l.isPeriod() && !date.isAfter(l.endDate == null ? l.getStartDate() : l.endDate))))
                    || (latest != null && latest.endDate != null && date.isAfter(latest.endDate)))
                return ResponseEntity.badRequest().body(Map.of("message","Check the previous start and end dates in History."));
            if (latest == null) periodLogRepository.save(new PeriodLog(me,date));
            else latest.setStartDate(date);
            existingProfile.setLastPeriodDate(date);
        }
        existingProfile.cycleMinDays = profile.cycleMinDays;
        existingProfile.cycleMaxDays = profile.cycleMaxDays;
        existingProfile.cycleContext = profile.cycleContext;
        existingProfile.predictionPaused = profile.predictionPaused;

        existingProfile.setAverageCycleLength(
                profile.getAverageCycleLength()
        );

        existingProfile.setPeriodDuration(
                profile.getPeriodDuration()
        );

        existingProfile.setRegularCycles(
                profile.getRegularCycles()
        );

        UserProfile updatedProfile =
                profileRepository.save(existingProfile);

        return ResponseEntity.ok(
                Map.of(
                        "message",
                        "Profile updated successfully",
                        "profileId",
                        updatedProfile.getId()
                )
        );
    }

    private String validate(UserProfile p) {
        if (p.getAge() == null || p.getAge() < 13 || p.getAge() > 100) return "Enter a valid age.";
        if (p.getAverageCycleLength()!=null && (p.getAverageCycleLength()<1 || p.getAverageCycleLength()>365))
            return "Enter 1 to 365 days or leave the interval blank.";
        if (p.getPeriodDuration()!=null && (p.getPeriodDuration()<1 || p.getPeriodDuration()>100))
            return "Check the bleeding duration.";
        if ((p.cycleMinDays==null)!=(p.cycleMaxDays==null) || p.cycleMinDays!=null &&
            (p.cycleMinDays<1 || p.cycleMaxDays>365 || p.cycleMinDays>p.cycleMaxDays))
            return "Enter both ends of your range in order, from 1 to 365 days.";
        if (p.cycleContext!=null && p.cycleContext.length()>255) return "Check your cycle context.";
        if (p.getLastPeriodDate() != null && p.getLastPeriodDate().isAfter(LocalDate.now(java.time.ZoneId.of("Asia/Kolkata")))) return "Period date cannot be in the future.";
        return null;
    }

    // Helper method to update the latest period log
}
