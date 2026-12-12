package com.aiinterview.copilot.dto;

import java.math.BigDecimal;
import java.util.List;

public record InterviewPerformanceSummary(int rubricAnswerCount, RubricAverages rubricAverages,
                                          List<TopicAverage> topics) {
    public record RubricAverages(BigDecimal correctness, BigDecimal relevance, BigDecimal clarity,
                                 BigDecimal completeness) {
    }

    public record TopicAverage(String topic, long answerCount, BigDecimal averageScore) {
    }
}
