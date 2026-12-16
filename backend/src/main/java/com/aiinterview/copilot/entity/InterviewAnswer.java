package com.aiinterview.copilot.entity;

import lombok.Data;
import com.aiinterview.copilot.dto.InterviewRubricScores;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class InterviewAnswer {

    private String question;
    private String answer;
    private com.aiinterview.copilot.dto.CodingPractice.Result codingResult;
    private Double score;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private InterviewRubricScores rubricScores;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String rubricVersion;
    private String questionId;
    private LocalDateTime submittedAt;
    private LocalDateTime evaluatedAt;
    private List<String> strengths;
    private List<String> weaknesses;
    private String feedback;
    private String improvedAnswer;
    private String status;

}
