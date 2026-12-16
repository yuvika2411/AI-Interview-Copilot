package com.aiinterview.copilot.entity;

import com.aiinterview.copilot.dto.InterviewRound;
import com.aiinterview.copilot.dto.InterviewQuestionResponse;
import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.index.CompoundIndex;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Document(collection = "interviews")
@CompoundIndex(name = "interviews_owner_started", def = "{ 'userId': 1, 'startedAt': -1, '_id': -1 }")
public class Interview {

    @Id
    private String id;

    private String userId;
    private String role;
    private InterviewRound round;
    private boolean proctored;
    private String focus;
    private List<com.aiinterview.copilot.dto.ProctoredEvent.Recorded> proctoredEvents;
    private List<com.aiinterview.copilot.dto.CodingPractice.Kind> questionPlan;
    private String jobDescription;
    private List<String> roleResumeSkills;
    private List<String> customResumeContext;
    private QuestionGrounding pendingGrounding;
    private Long revision;
    private LocalDateTime processingUntil;
    private LocalDateTime abandonedAt;
    private String abandonReason;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private int totalQuestions;
    private int answeredQuestions;
    private double overallScore;
    private String status;
    private com.aiinterview.copilot.dto.InterviewDifficulty difficulty;
    private List<InterviewAnswer> answers;

    private List<InterviewQuestionResponse> questions;
    private int currentQuestionIndex;
    private LocalDateTime questionStartedAt;
}
