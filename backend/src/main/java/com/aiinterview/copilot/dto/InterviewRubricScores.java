package com.aiinterview.copilot.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record InterviewRubricScores(
        @NotNull @Min(0) @Max(10) Integer correctness,
        @NotNull @Min(0) @Max(10) Integer relevance,
        @NotNull @Min(0) @Max(10) Integer clarity,
        @NotNull @Min(0) @Max(10) Integer completeness) {

    public static final String VERSION = "v1";

    public double average() {
        return (correctness + relevance + clarity + completeness) / 4.0;
    }
}
