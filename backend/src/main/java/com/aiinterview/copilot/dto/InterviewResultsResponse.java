package com.aiinterview.copilot.dto;

import com.aiinterview.copilot.entity.InterviewAnswer;
import java.time.LocalDateTime;
import java.util.List;

public record InterviewResultsResponse(String interviewId, String status, LocalDateTime startedAt,
        LocalDateTime completedAt, LocalDateTime abandonedAt, String abandonReason, int totalQuestions,
        int answeredQuestions, double overallScore, List<InterviewQuestionResponse> questions,
        List<InterviewAnswer> answers, String role, String jobDescription, InterviewPerformanceSummary performanceSummary, InterviewRound round,
        List<ProctoredEvent.Recorded> proctoredEvents) {
}
