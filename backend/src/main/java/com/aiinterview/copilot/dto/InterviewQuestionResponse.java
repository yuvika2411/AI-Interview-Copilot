package com.aiinterview.copilot.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.aiinterview.copilot.entity.QuestionGrounding.Status;

import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class InterviewQuestionResponse {

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String questionId;
    private CodingPractice.Kind kind;
    private CodingPractice.Problem codingProblem;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String topic;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Boolean followUp;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Status retrievalStatus;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<String> sourceChunkIds;

    public InterviewQuestionResponse(String question, String category, String difficulty) {
        this.question = question;
        this.category = category;
        this.difficulty = difficulty;
    }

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