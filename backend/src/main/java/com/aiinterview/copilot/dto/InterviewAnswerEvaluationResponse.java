package com.aiinterview.copilot.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Data
@Getter
@Setter
public class InterviewAnswerEvaluationResponse {

    @NotNull
    @Min(0)
    @Max(10)
    private Integer score;
    @NotNull
    @Size(max = 50)
    private List<@NotNull @Size(max = 2000) String> strengths;
    @NotNull
    @Size(max = 50)
    private List<@NotNull @Size(max = 2000) String> weaknesses;
    @NotBlank
    @Size(max = 8000)
    private String feedback;
    @NotBlank
    @Size(max = 8000)
    private String improvedAnswer;
}
