package com.aiinterview.copilot.dto;

import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;

public final class PracticeDtos {
    private PracticeDtos() {}

    public enum Section { PROJECT, EXPERIENCE }
    public enum Source { DRILL, INTERVIEW }
    public record BulletSelection(@NotNull Section section, @Min(0) @Max(49) int item, @Min(0) @Max(49) int bullet) {}
    public record BulletReview(String original, BulletSuggestion suggestion) {}
    public record BulletSuggestion(@NotBlank @Size(max = 1200) String feedback,
                                   @NotBlank @Size(max = 1800) String rewrite,
                                   @NotNull @Size(max = 800) String missingDetail) {}
    public record Answer(@NotBlank @Size(max = 8000) String answer) {}
    public record JobDescription(@NotBlank @Size(max = 4000) String description) {}
    public record Match(@NotBlank @Size(max = 500) String requirement,
                        @NotNull @Pattern(regexp = "SUPPORTED|WEAK|MISSING") String support,
                        @NotNull @Size(max = 1500) String evidence,
                        @NotBlank @Size(max = 1200) String suggestion) {}
    public record Assessment(String answer, String rubricVersion, InterviewRubricScores rubricScores,
                             Double score, String feedback, Instant submittedAt) {}
    public record DrillView(String id, String bullet, String question, List<Assessment> answers,
                            String followUp, Instant createdAt) {}

    public record ReplayRequest(@NotNull Source source, @NotBlank @Size(max = 64) String sourceId,
                                @Size(max = 64) String questionId, @NotBlank @Size(max = 8000) String answer) {}
    public record Comparison(@NotBlank @Size(max = 1000) String improvement,
                             @NotBlank @Size(max = 500) String beforeExcerpt,
                             @NotBlank @Size(max = 500) String afterExcerpt,
                             @NotBlank @Size(max = 1000) String remainingGap,
                             @NotBlank @Size(max = 500) String gapExcerpt) {}
    public record ReplayView(String id, String question, Assessment before, Assessment after,
                             Comparison comparison, Instant createdAt) {}
}
