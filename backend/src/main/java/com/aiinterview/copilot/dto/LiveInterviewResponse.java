package com.aiinterview.copilot.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
public class LiveInterviewResponse {

    private String interviewId;
    private String status;
    private int answeredQuestions;
    private int totalQuestions;
    private InterviewQuestionResponse nextQuestion;
    private LocalDateTime questionDeadline;
    private String pendingQuestionId;
    private String processingStatus;
    private LocalDateTime retryAvailableAt;
    private String abandonReason;
    private String role;
}