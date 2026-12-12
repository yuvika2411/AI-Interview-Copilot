package com.aiinterview.copilot.entity;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class InterviewAnswer {

    private String question;
    private String answer;
    private Integer score;
    private String questionId;
    private LocalDateTime submittedAt;
    private LocalDateTime evaluatedAt;
    private List<String> strengths;
    private List<String> weaknesses;
    private String feedback;
    private String improvedAnswer;
    private String status;

}