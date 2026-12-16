package com.aiinterview.copilot.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ResumeProfile(String sourceFingerprint, ResumeAnalysisResponse original,
                            ResumeAnalysisResponse confirmed, String targetRole) {
    public record Confirmation(@Size(max = 64) String sourceFingerprint,
                               @NotNull @Valid ResumeAnalysisResponse profile,
                               @Size(max = 120) String targetRole) {}
}
