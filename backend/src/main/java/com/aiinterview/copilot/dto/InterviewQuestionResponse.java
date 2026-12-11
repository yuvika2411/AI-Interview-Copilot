package com.aiinterview.copilot.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class InterviewQuestionResponse {

    @NotBlank
    @Size(max = 8000)
    private String question;
    @NotBlank
    @Size(max = 8000)
    private String category;
    @NotBlank
    @Size(max = 8000)
    @Pattern(regexp = "(?i)Easy|Medium|Hard")
    private String difficulty;
}