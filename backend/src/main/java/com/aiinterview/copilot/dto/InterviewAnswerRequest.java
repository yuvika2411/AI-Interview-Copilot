package com.aiinterview.copilot.dto;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class InterviewAnswerRequest {
    @NotBlank
    @Size(max = 8000)
    private String answer;
    @NotBlank
    @Size(max = 64)
    private String interviewId;
    @NotBlank
    @Size(max = 64)
    private String questionId;
}
