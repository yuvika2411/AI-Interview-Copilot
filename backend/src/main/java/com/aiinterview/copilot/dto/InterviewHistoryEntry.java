package com.aiinterview.copilot.dto;

import java.time.LocalDateTime;

public record InterviewHistoryEntry(String interviewId, String status, LocalDateTime startedAt,
        LocalDateTime completedAt, LocalDateTime abandonedAt, int totalQuestions, int answeredQuestions,
        double overallScore, String role, InterviewRound round) {
}
