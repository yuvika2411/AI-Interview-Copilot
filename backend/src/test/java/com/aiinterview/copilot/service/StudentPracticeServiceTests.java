package com.aiinterview.copilot.service;

import com.aiinterview.copilot.dto.InterviewAnswerEvaluationResponse;
import com.aiinterview.copilot.dto.InterviewRubricScores;
import com.aiinterview.copilot.dto.PracticeDtos.*;
import com.aiinterview.copilot.entity.AnswerReplay;
import com.aiinterview.copilot.entity.InterviewAnswer;
import com.aiinterview.copilot.dto.InterviewResultsResponse;
import java.util.List;
import com.aiinterview.copilot.entity.User;
import com.aiinterview.copilot.repository.ResumeAnalysisRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.web.server.ResponseStatusException;


import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class StudentPracticeServiceTests {
    private final MongoTemplate mongo = mock(MongoTemplate.class);
    private final GeminiService gemini = mock(GeminiService.class);
    private final InterviewService interviews = mock(InterviewService.class);
    private final StudentPracticeService service = new StudentPracticeService(mongo,
            mock(ResumeAnalysisRepository.class), gemini, interviews);

    @Test
    void scopesReplayLookupToAuthenticatedStudent() {
        assertThatThrownBy(() -> service.replay(user(), "other-comparison"))
                .isInstanceOfSatisfying(ResponseStatusException.class, ex -> assertThat(ex.getStatusCode().value()).isEqualTo(404));
        var query = ArgumentCaptor.forClass(Query.class);
        verify(mongo).findOne(query.capture(), eq(AnswerReplay.class));
        assertThat(query.getValue().getQueryObject()).containsEntry("userId", "owner");
    }

    @Test
    void replayKeepsOriginalAttemptAndUsesSameQuestionAndRubric() throws Exception {
        var first = new InterviewAnswer();
        first.setQuestionId("question");
        first.setQuestion("How did you find the OTP delay?");
        first.setAnswer("I read logs");
        first.setRubricVersion(InterviewRubricScores.VERSION);
        first.setRubricScores(new InterviewRubricScores(6,7,4,5));
        first.setScore(first.getRubricScores().average());
        first.setFeedback("Add detail");
        when(interviews.results(any(User.class), eq("interview"))).thenReturn(result("COMPLETED", first));
        when(mongo.insert(any(AnswerReplay.class))).thenAnswer(call -> call.getArgument(0));
        var evaluation = new InterviewAnswerEvaluationResponse();
        evaluation.setRubricScores(new InterviewRubricScores(8,8,8,8));
        evaluation.setFeedback("Clear");
        when(gemini.evaluateInterviewAnswer(first.getQuestion(), "I compared queue and provider times")).thenReturn(evaluation);
        when(gemini.compareReplay(anyString(),anyString(),anyString())).thenReturn(
                new Comparison("Names two measurements","read logs","queue and provider times","Give values","provider times"));
        var saved = service.replay(user(), new ReplayRequest(Source.INTERVIEW,"interview","question","I compared queue and provider times"));
        assertThat(saved.before().answer()).isEqualTo(first.getAnswer());
        assertThat(saved.after().rubricVersion()).isEqualTo(saved.before().rubricVersion());
        assertThat(saved.after().answer()).isNotEqualTo(saved.before().answer());
        assertThat(saved.question()).isEqualTo(first.getQuestion());
        assertThat(first.getAnswer()).isEqualTo("I read logs");
    }

    @Test
    void rejectsPracticeBeforeInterviewCompletion() {
        when(interviews.results(any(User.class), eq("interview"))).thenReturn(result("IN_PROGRESS", new InterviewAnswer()));
        assertThatThrownBy(() -> service.replay(user(), new ReplayRequest(Source.INTERVIEW, "interview", "question", "answer")))
                .isInstanceOfSatisfying(ResponseStatusException.class, ex -> assertThat(ex.getStatusCode().value()).isEqualTo(409));
        verifyNoInteractions(gemini);
    }

    private InterviewResultsResponse result(String status, InterviewAnswer answer) {
        return new InterviewResultsResponse("interview", status, null, null, null, null, 1, 1, 5.5,
                List.of(), List.of(answer), null, null, null, null, List.of());
    }

    private User user() {
        var user = new User();
        user.setId("owner");
        return user;
    }
}
