package com.femora.backend.wellness;

import com.femora.backend.checkin.WellnessService;
import com.femora.backend.checkin.WellnessService.WellnessResponse;
import com.femora.backend.profile.UserProfile;
import com.femora.backend.profile.UserProfileRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class WellnessInsightService {

    private final WellnessService wellnessService;
    private final UserProfileRepository profileRepository;

    public WellnessInsightService(
            WellnessService wellnessService,
            UserProfileRepository profileRepository) {

        this.wellnessService = wellnessService;
        this.profileRepository = profileRepository;
    }

    @Transactional(readOnly = true)
    public List<WellnessInsightResponse> getInsights(Long userId) {

        Integer age = profileRepository.findByUserId(userId)
                .map(UserProfile::getAge)
                .orElse(null);

        WellnessResponse today =
                wellnessService.getToday(userId);

        List<WellnessResponse> history =
                wellnessService.getWeeklyHistory(userId);

        List<WellnessInsightResponse> insights =
                new ArrayList<>();

        addSleepInsight(insights, age, today.sleepHours());

        addHydrationInsight(
                insights,
                today.hydrationCups(),
                today.hydrationGoal()
        );

        addMoodInsight(insights, today.mood());

        addWeeklySleepInsight(insights, age, history);

        return insights;
    }

    // ------------------------------------------------
    // SLEEP INSIGHTS
    // ------------------------------------------------

    private void addSleepInsight(
            List<WellnessInsightResponse> insights,
            Integer age,
            Double sleepHours) {

        if (sleepHours == null) {

            insights.add(createInsight(
                    "SLEEP_00",
                    "SLEEP",
                    "INFO",
                    "Track your sleep",
                    "Log your sleep duration to receive "
                            + "personalized sleep insights.",
                    "No sleep record is available for today.",
                    null,
                    null
            ));

            return;
        }

        Integer minimum =
                WellnessRules.minimumSleepHours(age);

        String recommendedRange =
                WellnessRules.recommendedSleepRange(age);

        if (minimum == null) {

            insights.add(createInsight(
                    "SLEEP_01",
                    "SLEEP",
                    "INFO",
                    "Understand your sleep",
                    "Complete your age information to receive "
                            + "age-appropriate sleep guidance.",
                    "You recorded " + sleepHours
                            + " hours of sleep, but an applicable "
                            + "age-based recommendation is unavailable.",
                    "CDC",
                    WellnessRules.CDC_SLEEP_URL
            ));

            return;
        }

        if (WellnessRules.isBelowSleepRecommendation(
                age, sleepHours)) {

            insights.add(createInsight(
                    "SLEEP_02",
                    "SLEEP",
                    "SUGGESTION",
                    "Make time for sleep",
                    "Consider allowing enough time for sleep "
                            + "and maintaining a regular bedtime.",
                    "You recorded " + sleepHours
                            + " hours of sleep. The general "
                            + "recommendation for your age group is "
                            + recommendedRange + ".",
                    "CDC",
                    WellnessRules.CDC_SLEEP_URL
            ));

        } else {

            insights.add(createInsight(
                    "SLEEP_03",
                    "SLEEP",
                    "INFO",
                    "Your sleep duration",
                    "Sleep quality and consistency are also "
                            + "important. Continue tracking "
                            + "your sleep habits.",
                    "You recorded " + sleepHours
                            + " hours of sleep. The general "
                            + "recommendation for your age group is "
                            + recommendedRange + ".",
                    "CDC",
                    WellnessRules.CDC_SLEEP_URL
            ));
        }
    }

    // ------------------------------------------------
    // HYDRATION INSIGHTS
    // ------------------------------------------------

    private void addHydrationInsight(
            List<WellnessInsightResponse> insights,
            Integer cups,
            int goal) {

        if (cups == null) {

            insights.add(createInsight(
                    "WATER_00",
                    "HYDRATION",
                    "INFO",
                    "Track your hydration",
                    "Log your water intake throughout the day.",
                    "No hydration record is available for today.",
                    "NHS",
                    WellnessRules.NHS_HYDRATION_URL
            ));

            return;
        }

        int remaining =
                WellnessRules.remainingHydrationCups(cups, goal);

        if (remaining > 0) {

            insights.add(createInsight(
                    "WATER_01",
                    "HYDRATION",
                    "SUGGESTION",
                    "Keep track of your hydration",
                    "You have " + remaining
                            + " cups remaining toward your "
                            + "tracking goal. Drink regularly "
                            + "according to your individual needs.",
                    "You recorded " + cups + " of "
                            + goal + " cups today.",
                    "NHS",
                    WellnessRules.NHS_HYDRATION_URL
            ));

        } else {

            insights.add(createInsight(
                    "WATER_02",
                    "HYDRATION",
                    "POSITIVE",
                    "Hydration tracking goal reached",
                    "You have reached your tracking goal. "
                            + "Your actual fluid needs may vary.",
                    "You recorded " + cups
                            + " cups against a tracking goal of "
                            + goal + " cups.",
                    "NHS",
                    WellnessRules.NHS_HYDRATION_URL
            ));
        }
    }

    // ------------------------------------------------
    // MOOD INSIGHTS
    // ------------------------------------------------

    private void addMoodInsight(
            List<WellnessInsightResponse> insights,
            String mood) {

        if (mood == null || mood.isBlank()) {

            insights.add(createInsight(
                    "MOOD_00",
                    "MOOD",
                    "INFO",
                    "Check in with yourself",
                    "Take a moment to reflect on how "
                            + "you are feeling today.",
                    "No mood has been recorded today.",
                    null,
                    null
            ));

            return;
        }

        String normalizedMood =
                mood.trim().toLowerCase(Locale.ROOT);

        String title;
        String message;

        switch (normalizedMood) {

            case "calm" -> {
                title = "Enjoy your calm moments";
                message = "Take a moment to appreciate "
                        + "what feels peaceful today.";
            }

            case "bright" -> {
                title = "Celebrate the positive";
                message = "Consider reflecting on something "
                        + "that went well today.";
            }

            case "tired" -> {
                title = "Be mindful of your energy";
                message = "Consider taking a comfortable "
                        + "break if you feel you need one.";
            }

            case "thoughtful" -> {
                title = "Make space for reflection";
                message = "Consider writing your thoughts "
                        + "in your personal journal.";
            }

            case "energized" -> {
                title = "Enjoy your energy";
                message = "Consider doing an activity "
                        + "that you enjoy and feel comfortable with.";
            }

            default -> {
                title = "Your emotional wellness";
                message = "Continue checking in with "
                        + "your feelings and personal needs.";
            }
        }

        insights.add(createInsight(
                "MOOD_01",
                "MOOD",
                "INFO",
                title,
                message,
                "You selected the mood: " + normalizedMood + ".",
                null,
                null
        ));
    }

    // ------------------------------------------------
    // SEVEN-DAY SLEEP PATTERN
    // ------------------------------------------------

    private void addWeeklySleepInsight(
            List<WellnessInsightResponse> insights,
            Integer age,
            List<WellnessResponse> history) {

        Integer minimum =
                WellnessRules.minimumSleepHours(age);

        if (minimum == null) {
            return;
        }

        List<WellnessResponse> recordedDays = history.stream()
                .filter(day -> day.sleepHours() != null)
                .filter(day -> Double.isFinite(day.sleepHours()))
                .filter(day -> day.sleepHours() >= 0
                        && day.sleepHours() <= 24)
                .toList();

        if (recordedDays.size() < 3) {
            return;
        }

        long shortSleepDays = recordedDays.stream()
                .filter(day ->
                        WellnessRules.isBelowSleepRecommendation(
                                age, day.sleepHours()))
                .count();

        double averageSleep = recordedDays.stream()
                .mapToDouble(WellnessResponse::sleepHours)
                .average()
                .orElse(0);

        if (shortSleepDays >= 3) {

            insights.add(createInsight(
                    "SLEEP_04",
                    "WEEKLY",
                    "SUGGESTION",
                    "Notice your recent sleep pattern",
                    "Consider maintaining a consistent sleep "
                            + "schedule. If sleep problems persist, "
                            + "consider speaking with a healthcare "
                            + "professional.",
                    shortSleepDays + " of your "
                            + recordedDays.size()
                            + " recorded days in the past seven days "
                            + "were below the general age-based "
                            + "sleep recommendation. Your recorded "
                            + "average was "
                            + String.format(
                            Locale.ROOT,
                            "%.1f",
                            averageSleep
                    )
                            + " hours.",
                    "CDC",
                    WellnessRules.CDC_SLEEP_URL
            ));
        }
    }

    // ------------------------------------------------
    // COMMON RESPONSE BUILDER
    // ------------------------------------------------

    private WellnessInsightResponse createInsight(
            String ruleId,
            String category,
            String status,
            String title,
            String message,
            String reason,
            String source,
            String sourceUrl) {

        return new WellnessInsightResponse(
                ruleId,
                category,
                status,
                title,
                message,
                reason,
                source,
                sourceUrl,
                WellnessRules.RULE_VERSION
        );
    }
}