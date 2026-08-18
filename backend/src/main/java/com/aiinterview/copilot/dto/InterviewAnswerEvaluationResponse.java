package com.aiinterview.copilot.dto;

import lombok.Data;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Data
@Getter
@Setter
public class InterviewAnswerEvaluationResponse {

    private int score;
    private List<String> strengths;
    private List<String> weaknesses;
    private String feedback;
    private String improvedAnswer;
}
