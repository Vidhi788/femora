package com.femora.backend.wellness;

public record WellnessInsightResponse(

        String ruleId,
        String category,
        String status,
        String title,
        String message,
        String reason,
        String source,
        String sourceUrl,
        String ruleVersion

) {
}