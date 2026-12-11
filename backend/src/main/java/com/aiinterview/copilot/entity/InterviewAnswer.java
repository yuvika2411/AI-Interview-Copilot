package com.aiinterview.copilot.entity;

import lombok.Data;

import java.util.List;

@Data
public class InterviewAnswer {

    private String question;
    private String answer;
    private int score;
    private List<String> strengths;
    private List<String> weaknesses;
    private String feedback;
    private String improvedAnswer;
    private String status;

}