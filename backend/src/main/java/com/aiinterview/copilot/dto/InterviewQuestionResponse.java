package com.aiinterview.copilot.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class InterviewQuestionResponse {

    private String question;
    private String category;
    private String difficulty;
}