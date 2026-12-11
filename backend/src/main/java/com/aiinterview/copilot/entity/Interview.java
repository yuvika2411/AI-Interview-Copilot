package com.aiinterview.copilot.entity;

import com.aiinterview.copilot.dto.InterviewQuestionResponse;
import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Document(collection = "interviews")
public class Interview {

    @Id
    private String id;

    private String userId;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private int totalQuestions;
    private int answeredQuestions;
    private double overallScore;
    private String status;
    private List<InterviewAnswer> answers;

    private List<InterviewQuestionResponse> questions;
    private int currentQuestionIndex;
    private LocalDateTime questionStartedAt;
}
