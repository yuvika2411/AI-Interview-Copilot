package com.aiinterview.copilot.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.Instant;

@Data
@AllArgsConstructor
public class LiveInterviewResponse {

    private String interviewId;
    private String status;
    private int answeredQuestions;
    private int totalQuestions;
    private InterviewQuestionResponse nextQuestion;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant questionDeadline;
    private String pendingQuestionId;
    private String processingStatus;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant retryAvailableAt;
    private String abandonReason;
    private String role;
    private InterviewRound round;
    private boolean proctored;
}