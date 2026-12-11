package com.femora.backend.wellness;

public final class WellnessRules {

    private WellnessRules() {
    }

    public static final String CDC_SLEEP_URL =
            "https://www.cdc.gov/sleep/about/";

    public static final String NHS_HYDRATION_URL =
            "https://www.nhs.uk/live-well/eat-well/"
                    + "food-guidelines-and-food-labels/"
                    + "water-drinks-nutrition/";

    public static final String RULE_VERSION = "1.0";

    public static Integer minimumSleepHours(Integer age) {

        if (age == null || age < 6 || age > 120) {
            return null;
        }

        if (age <= 12) {
            return 9;
        }

        if (age <= 17) {
            return 8;
        }

        return 7;
    }

    public static String recommendedSleepRange(Integer age) {

        if (minimumSleepHours(age) == null) {
            return null;
        }

        if (age <= 12) {
            return "9-12 hours";
        }

        if (age <= 17) {
            return "8-10 hours";
        }

        if (age <= 60) {
            return "7 or more hours";
        }

        if (age <= 64) {
            return "7-9 hours";
        }

        return "7-8 hours";
    }

    public static boolean isBelowSleepRecommendation(
            Integer age, Double sleepHours) {

        Integer minimum = minimumSleepHours(age);

        return minimum != null
                && sleepHours != null
                && Double.isFinite(sleepHours)
                && sleepHours >= 0
                && sleepHours <= 24
                && sleepHours < minimum;
    }

    public static int remainingHydrationCups(
            int recordedCups, int goal) {

        return Math.max(0, goal - recordedCups);
    }
}