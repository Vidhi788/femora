package com.femora.backend.journal;

import com.femora.backend.cycle.CycleCalculator;
import com.femora.backend.cycle.PeriodLogRepository;
import com.femora.backend.profile.UserProfileRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;

/**
 * Saves and reads journal notes. Every method takes the user's id from the login token,
 * never from the request, so people can only touch their own notes.
 */
@Service
public class JournalService {

    public static final Set<String> MOODS =
            Set.of("Calm", "Bright", "Tired", "Thoughtful", "Energized");

    public static final Set<String> SYMPTOMS = Set.of(
            "Cramps", "Headache", "Bloating", "Fatigue", "Mood swings",
            "Acne", "Back pain", "Nausea", "Cravings", "Poor sleep", "Symptom-free", "Irritability", "Breast tenderness",
            "Hot flashes", "Night sweats", "Pelvic pain", "Bowel pain", "Bladder pain", "Daily activities affected");

    private static final int MAX_NOTE = 500;
    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");
    private final JournalRepository repo;
    private final PeriodLogRepository periods;
    private final UserProfileRepository profiles;

    public JournalService(JournalRepository repo, PeriodLogRepository periods, UserProfileRepository profiles) {
        this.repo = repo;
        this.periods = periods;
        this.profiles = profiles;
    }

    public record Input(LocalDate date, String mood, List<String> symptoms, String note) {}

    private record CycleInfo(Integer day, String phase) {}

    // --------------------------------------------------
    // READ
    // --------------------------------------------------

    /** Newest first. When days is null or zero, everything is returned. */
    public List<JournalEntry> list(Long userId, Integer days) {
        if (days == null || days <= 0) {
            return repo.findByUserIdOrderByEntryDateDescIdDesc(userId);
        }

        LocalDate from = LocalDate.now(ZONE).minusDays(Math.min(days, 3650));
        return repo.findByUserIdAndEntryDateGreaterThanEqualOrderByEntryDateDescIdDesc(userId, from);
    }

    // --------------------------------------------------
    // WRITE
    // --------------------------------------------------

    public JournalEntry create(Long userId, Input input) {
        Input clean = validate(input);

        JournalEntry entry = new JournalEntry();
        entry.setUserId(userId);
        apply(entry, clean);

        return repo.save(entry);
    }

    public JournalEntry update(Long userId, Long id, Input input) {
        Input clean = validate(input);

        JournalEntry entry = repo.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new NoSuchElementException("That note was not found."));

        apply(entry, clean);

        return repo.save(entry);
    }

    public void delete(Long userId, Long id) {
        JournalEntry entry = repo.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new NoSuchElementException("That note was not found."));

        repo.delete(entry);
    }

    /** The dashboard's "How are you feeling today?" buttons: one mood entry per day. */
    public JournalEntry checkin(Long userId, LocalDate date, String mood) {
        if (mood == null || !MOODS.contains(mood)) {
            throw new IllegalArgumentException("Choose one of the moods.");
        }
        checkDate(date);

        JournalEntry entry = repo.findFirstByUserIdAndEntryDateOrderByIdAsc(userId, date)
                .orElseGet(() -> {
                    JournalEntry fresh = new JournalEntry();
                    fresh.setUserId(userId);
                    fresh.setEntryDate(date);
                    return fresh;
                });

        entry.setMood(mood);

        CycleInfo info = cycleInfo(userId, date);
        entry.setCycleDay(info.day());
        entry.setPhase(info.phase());
        entry.setUpdatedAt(LocalDateTime.now());

        return repo.save(entry);
    }

    // --------------------------------------------------
    // HELPERS
    // --------------------------------------------------

    public static List<String> splitSymptoms(String stored) {
        if (stored == null || stored.isBlank()) {
            return List.of();
        }
        return Arrays.asList(stored.split(","));
    }

    private void apply(JournalEntry entry, Input input) {
        entry.setEntryDate(input.date());
        entry.setMood(input.mood());
        entry.setSymptoms(input.symptoms().isEmpty() ? null : String.join(",", input.symptoms()));
        entry.setNote(input.note());

        CycleInfo info = cycleInfo(entry.getUserId(), input.date());
        entry.setCycleDay(info.day());
        entry.setPhase(info.phase());
        entry.setUpdatedAt(LocalDateTime.now());
    }

    private Input validate(Input input) {
        if (input == null) {
            throw new IllegalArgumentException("Nothing to save.");
        }

        checkDate(input.date());

        String mood = blankToNull(input.mood());
        if (mood != null && !MOODS.contains(mood)) {
            throw new IllegalArgumentException("Choose one of the moods.");
        }

        List<String> symptoms = new ArrayList<>();
        if (input.symptoms() != null) {
            for (String raw : input.symptoms()) {
                if (raw == null || raw.isBlank()) {
                    continue;
                }
                String name = raw.trim();
                if (!SYMPTOMS.contains(name)) {
                    throw new IllegalArgumentException("Choose symptoms from the list.");
                }
                if (!symptoms.contains(name)) {
                    symptoms.add(name);
                }
            }
        }

        if (symptoms.size()>1 && symptoms.contains("Symptom-free"))
            throw new IllegalArgumentException("Choose either symptom-free or your symptoms for this entry.");
        String note = blankToNull(input.note());
        if (note != null && note.length() > MAX_NOTE) {
            throw new IllegalArgumentException("Notes can be up to 500 characters.");
        }

        if (mood == null && symptoms.isEmpty() && note == null) {
            throw new IllegalArgumentException("Pick a mood, a symptom or write a note.");
        }

        return new Input(input.date(), mood, symptoms, note);
    }

    private static void checkDate(LocalDate date) {
        if (date == null) {
            throw new IllegalArgumentException("Choose a date.");
        }

        LocalDate today = LocalDate.now(ZONE);

        if (date.isAfter(today)) {
            throw new IllegalArgumentException("That date is in the future.");
        }
        if (date.isBefore(today.minusYears(5))) {
            throw new IllegalArgumentException("That date is too far back.");
        }
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    // --------------------------------------------------
    // CYCLE DAY AND PHASE FOR A GIVEN DATE
    // --------------------------------------------------

    private CycleInfo cycleInfo(Long userId, LocalDate date) {
        var profile=profiles.findByUserId(userId).orElse(null);
        if(profile==null) return new CycleInfo(null,null);
        var logs=periods.findByUserIdOrderByStartDateDesc(userId).stream()
                .filter(l->!l.getStartDate().isAfter(date)).toList();
        var summary=CycleCalculator.calculate(profile,date,logs,new CycleCalculator.Accuracy(null,0,0,null));
        return new CycleInfo(summary.cycleDay(),summary.phase());
    }
}
