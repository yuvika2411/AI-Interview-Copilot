package com.aiinterview.copilot.service;

import com.aiinterview.copilot.dto.InterviewAnswerEvaluationResponse;
import com.aiinterview.copilot.dto.InterviewAnswerRequest;
import com.aiinterview.copilot.dto.InterviewRubricScores;
import com.aiinterview.copilot.dto.InterviewPerformanceSummary;
import com.aiinterview.copilot.entity.InterviewAnswer;
import com.aiinterview.copilot.dto.InterviewQuestionResponse;
import com.aiinterview.copilot.entity.Interview;
import com.aiinterview.copilot.entity.ResumeAnalysis;
import com.aiinterview.copilot.entity.QuestionGrounding;
import com.aiinterview.copilot.dto.LiveInterviewResponse;
import com.aiinterview.copilot.repository.ResumeAnalysisRepository;
import com.aiinterview.copilot.entity.User;
import com.aiinterview.copilot.repository.InterviewRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.mongodb.client.result.UpdateResult;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.SliceImpl;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.convert.MappingMongoConverter;
import org.springframework.data.mongodb.core.convert.MongoCustomConversions;
import org.springframework.data.mongodb.core.convert.NoOpDbRefResolver;
import org.springframework.data.mongodb.core.mapping.MongoMappingContext;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class InterviewServiceTests {
    private final InterviewRepository repository = mock(InterviewRepository.class);
    private final MongoTemplate mongo = mock(MongoTemplate.class);
    private final GeminiService gemini = mock(GeminiService.class);
    private final ResumeAnalysisRepository resumes = mock(ResumeAnalysisRepository.class);
    private final KnowledgeRetrievalService knowledge = mock(KnowledgeRetrievalService.class);
    private final InterviewService service = new InterviewService(repository, gemini, mongo, resumes, knowledge, mock(CodingJudge.class));
    private final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
    private final AtomicReference<Interview> stored = new AtomicReference<>();
    private final User owner = user("owner");

    @BeforeEach
    void setUp() throws Exception {
        when(knowledge.lookup(any())).thenReturn(new QuestionGrounding(QuestionGrounding.Status.DISABLED, List.of()));
        when(repository.insert(any(Interview.class))).thenAnswer(call -> {
            Interview created = call.getArgument(0);
            created.setId("session");
            stored.set(copy(created));
            return copy(created);
        });
        when(repository.findById("session")).thenAnswer(call -> Optional.ofNullable(copy(stored.get())));
        when(mongo.updateFirst(any(Query.class), any(Update.class), eq(Interview.class))).thenAnswer(call -> {
            Query query = call.getArgument(0);
            Update update = call.getArgument(1);
            synchronized (stored) {
                Interview current = stored.get();
                Document match = query.getQueryObject();
                if (!Objects.equals(current.getRevision(), match.get("revision"))
                        || !current.getUserId().equals(match.get("userId"))) {
                    return UpdateResult.acknowledged(0, 0L, null);
                }
                ObjectNode merged = mapper.valueToTree(current);
                ObjectNode changes = mapper.valueToTree(update.getUpdateObject().get("$set"));
                merged.setAll(changes);
                stored.set(mapper.treeToValue(merged, Interview.class));
                return UpdateResult.acknowledged(1, 1L, null);
            }
        });
        when(gemini.generateFirstInterviewQuestion())
                .thenReturn(new InterviewQuestionResponse("First?", "Java", "Easy"));
        when(gemini.generateNextInterviewQuestion(anyString(), anyString()))
                .thenReturn(new InterviewQuestionResponse("Next?", "Java", "Medium"));
        var evaluation = new InterviewAnswerEvaluationResponse();
        evaluation.setRubricScores(new InterviewRubricScores(9, 8, 7, 7));
        evaluation.setFeedback("Good");
        when(gemini.evaluateInterviewAnswer(anyString(), anyString())).thenAnswer(call -> {
            assertThat(stored.get().getAnswers().getLast().getStatus()).isEqualTo("PENDING");
            return evaluation;
        });
    }

    @Test
    void serializesQuestionDeadlineAndRetryCooldownAsUtcInstants() throws Exception {
        var started = service.startInterview(owner, 2, null, null);
        var deadline = stored.get().getQuestionStartedAt().plusMinutes(2)
                .atZone(ZoneId.systemDefault()).toInstant();
        assertThat(mapper.valueToTree(started).get("questionDeadline").asText()).isEqualTo(deadline.toString());

        doThrow(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE))
                .when(gemini).evaluateInterviewAnswer(anyString(), anyString());
        assertStatus(HttpStatus.SERVICE_UNAVAILABLE,
                () -> service.submitAnswer(owner, request(started.getNextQuestion().getQuestionId())));
        var pending = service.getLiveInterviewResponse(owner, "session");
        var retryAt = stored.get().getProcessingUntil().atZone(ZoneId.systemDefault()).toInstant();
        assertThat(mapper.valueToTree(pending).get("retryAvailableAt").asText()).isEqualTo(retryAt.toString());
        assertThat(pending.getQuestionDeadline()).isNull();
    }

    @Test
    void createsResumesAndCompletesInterviewAndRejectsDelayedAnswers() throws Exception {
        var started = service.startInterview(owner, 2, null, null);
        String firstId = started.getNextQuestion().getQuestionId();
        var resumed = service.getLiveInterviewResponse(owner, "session");
        assertThat(resumed.getQuestionDeadline()).isEqualTo(started.getQuestionDeadline());
        assertThat(resumed.getNextQuestion().getQuestionId()).isEqualTo(firstId);

        var afterFirst = service.submitAnswer(owner, request(firstId));
        String secondId = afterFirst.getNextQuestion().getQuestionId();
        assertThat(secondId).isNotEqualTo(firstId);
        assertStatus(HttpStatus.CONFLICT, () -> service.submitAnswer(owner, request(firstId)));
        assertStatus(HttpStatus.CONFLICT, () -> service.retry(owner, "session", firstId));
        assertThat(service.submitAnswer(owner, request(secondId)).getStatus()).isEqualTo("COMPLETED");
        assertStatus(HttpStatus.CONFLICT, () -> service.abandon(owner, "session"));

        var results = service.results(owner, "session");
        assertThat(results.completedAt()).isNotNull();
        assertThat(results.overallScore()).isEqualTo(7.75);
        assertThat(results.answers()).extracting(answer -> answer.getQuestionId()).containsExactly(firstId, secondId);
        assertThat(results.answers()).allSatisfy(answer -> {
            assertThat(answer.getSubmittedAt()).isNotNull();
            assertThat(answer.getEvaluatedAt()).isNotNull();
            assertThat(answer.getFeedback()).isEqualTo("Good");
            assertThat(answer.getScore()).isEqualTo(7.75);
            assertThat(answer.getRubricVersion()).isEqualTo("v1");
            assertThat(answer.getRubricScores()).isEqualTo(new InterviewRubricScores(9, 8, 7, 7));
        });
        verify(gemini, times(2)).evaluateInterviewAnswer(anyString(), anyString());
    }

    @Test
    void enforcesOwnershipAndReturnsOnlyOwnerHistory() {
        String questionId = service.startInterview(owner, 1, null, null).getNextQuestion().getQuestionId();
        User other = user("other");
        assertStatus(HttpStatus.FORBIDDEN, () -> service.getLiveInterviewResponse(other, "session"));
        assertStatus(HttpStatus.FORBIDDEN, () -> service.submitAnswer(other, request(questionId)));
        assertStatus(HttpStatus.FORBIDDEN, () -> service.retry(other, "session", questionId));
        assertStatus(HttpStatus.FORBIDDEN, () -> service.results(other, "session"));
        assertStatus(HttpStatus.FORBIDDEN, () -> service.abandon(other, "session"));
        when(repository.findAllByUserId(eq("other"), any(PageRequest.class)))
                .thenReturn(new SliceImpl<>(List.of()));
        when(repository.findAllByUserId(eq("owner"), any(PageRequest.class)))
                .thenReturn(new SliceImpl<>(List.of(copy(stored.get()))));
        assertThat(service.history(other, 0, 20).getContent()).isEmpty();
        assertThat(service.history(owner, 0, 20).getContent()).hasSize(1);
    }

    @Test
    void handlesManualAbandonmentAndQuestionExpiration() throws Exception {
        String questionId = service.startInterview(owner, 1, null, null).getNextQuestion().getQuestionId();
        assertThat(service.abandon(owner, "session").getAbandonReason()).isEqualTo("USER_ABANDONED");
        assertThat(service.abandon(owner, "session").getStatus()).isEqualTo("ABANDONED");
        assertStatus(HttpStatus.CONFLICT, () -> service.submitAnswer(owner, request(questionId)));
        String expiredId = service.startInterview(owner, 1, null, null).getNextQuestion().getQuestionId();
        stored.get().setQuestionStartedAt(LocalDateTime.now().minusMinutes(3));
        assertStatus(HttpStatus.CONFLICT, () -> service.submitAnswer(owner, request(expiredId)));
        assertThat(service.results(owner, "session").abandonReason()).isEqualTo("QUESTION_EXPIRED");
        verify(gemini, never()).evaluateInterviewAnswer(anyString(), anyString());
    }

    @Test
    void mapsLegacyQuestionsAndUpdatesDocumentsWithoutRevision() {
        service.startInterview(owner, 1, null, null);
        stored.get().setRevision(null);
        stored.get().getQuestions().getFirst().setQuestionId(null);
        String id = service.getLiveInterviewResponse(owner, "session").getNextQuestion().getQuestionId();
        assertThat(service.getLiveInterviewResponse(owner, "session").getNextQuestion().getQuestionId()).isEqualTo(id);
        assertThat(service.submitAnswer(owner, request(id)).getStatus()).isEqualTo("COMPLETED");
    }

    @Test
    void persistsAnswerAndRetriesFailedEvaluationThenResumesFromSavedEvaluation() throws Exception {
        String id = service.startInterview(owner, 2, null, null).getNextQuestion().getQuestionId();
        var evaluation = new InterviewAnswerEvaluationResponse();
        evaluation.setRubricScores(new InterviewRubricScores(8, 6, 7, 7));
        doThrow(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE)).doReturn(evaluation)
                .when(gemini).evaluateInterviewAnswer(anyString(), anyString());
        when(gemini.generateNextInterviewQuestion(anyString(), anyString()))
                .thenThrow(new ResponseStatusException(HttpStatus.GATEWAY_TIMEOUT))
                .thenReturn(new InterviewQuestionResponse("Retry?", "Java", "Hard"));
        assertStatus(HttpStatus.SERVICE_UNAVAILABLE, () -> service.submitAnswer(owner, request(id)));
        assertThat(service.getLiveInterviewResponse(owner, "session").getPendingQuestionId()).isEqualTo(id);
        assertThat(service.results(owner, "session").answers().getFirst().getScore()).isNull();
        assertStatus(HttpStatus.CONFLICT, () -> service.submitAnswer(owner, request(id)));
        assertStatus(HttpStatus.CONFLICT, () -> service.retry(owner, "session", id));

        // The accepted answer remains retryable even after its original question deadline.
        stored.get().setQuestionStartedAt(LocalDateTime.now().minusMinutes(3));
        allowRetry();
        assertStatus(HttpStatus.GATEWAY_TIMEOUT, () -> service.retry(owner, "session", id));
        assertThat(service.results(owner, "session").answers().getFirst().getScore()).isEqualTo(7.0);
        allowRetry();
        assertThat(service.retry(owner, "session", id).getNextQuestion().getQuestion()).isEqualTo("Retry?");
        assertThat(service.results(owner, "session").answers()).hasSize(1);
        verify(gemini, times(2)).evaluateInterviewAnswer(anyString(), anyString());
        verify(gemini, times(2)).generateNextInterviewQuestion(anyString(), anyString());
    }

    @Test
    void retryAfterFollowUpOnlyFailureKeepsTheSavedEvaluation() throws Exception {
        String questionId = service.startInterview(owner, 2, null, null).getNextQuestion().getQuestionId();
        when(gemini.generateNextInterviewQuestion(anyString(), anyString()))
                .thenThrow(new ResponseStatusException(HttpStatus.GATEWAY_TIMEOUT))
                .thenReturn(new InterviewQuestionResponse("Retry follow-up?", "Java", "Medium"));

        assertStatus(HttpStatus.GATEWAY_TIMEOUT, () -> service.submitAnswer(owner, request(questionId)));
        var before = service.results(owner, "session");
        var saved = before.answers().getFirst();
        assertThat(before.questions()).hasSize(1);
        assertThat(before.answers()).hasSize(1);
        assertThat(saved.getStatus()).isEqualTo("EVALUATED");
        assertThat(saved.getScore()).isEqualTo(7.75);
        assertThat(saved.getRubricVersion()).isEqualTo("v1");
        assertThat(saved.getEvaluatedAt()).isNotNull();
        assertStatus(HttpStatus.CONFLICT, () -> service.retry(owner, "session", questionId));
        verify(gemini, times(1)).evaluateInterviewAnswer("First?", "An answer");
        verify(gemini, times(1)).generateNextInterviewQuestion("First?", "An answer");

        allowRetry();
        var resumed = service.retry(owner, "session", questionId);
        var after = service.results(owner, "session");
        assertThat(resumed.getNextQuestion().getQuestionId()).isNotEqualTo(questionId);
        assertThat(after.questions()).hasSize(2);
        assertThat(after.answers()).hasSize(1);
        var finished = after.answers().getFirst();
        assertThat(finished.getStatus()).isEqualTo("ANSWERED");
        assertThat(finished.getQuestionId()).isEqualTo(saved.getQuestionId());
        assertThat(finished.getAnswer()).isEqualTo(saved.getAnswer());
        assertThat(finished.getSubmittedAt()).isEqualTo(saved.getSubmittedAt());
        assertThat(finished.getEvaluatedAt()).isEqualTo(saved.getEvaluatedAt());
        assertThat(finished.getScore()).isEqualTo(saved.getScore());
        assertThat(finished.getFeedback()).isEqualTo(saved.getFeedback());
        assertThat(finished.getRubricScores()).isEqualTo(saved.getRubricScores());
        assertThat(finished.getRubricVersion()).isEqualTo(saved.getRubricVersion());
        assertStatus(HttpStatus.CONFLICT, () -> service.retry(owner, "session", questionId));
        verify(gemini, times(1)).evaluateInterviewAnswer("First?", "An answer");
        verify(gemini, times(2)).generateNextInterviewQuestion("First?", "An answer");
    }


    @Test
    void olderMongoResultsKeepTheirSavedScoresAndOmitRubricFields() throws Exception {
        var conversions = MongoCustomConversions.create(adapter -> {});
        var context = new MongoMappingContext();
        context.setSimpleTypeHolder(conversions.getSimpleTypeHolder());
        var converter = new MappingMongoConverter(NoOpDbRefResolver.INSTANCE, context);
        converter.setCustomConversions(conversions);
        converter.afterPropertiesSet();
        Interview old = converter.read(Interview.class, new Document("_id", "session")
                .append("userId", "owner").append("status", "COMPLETED").append("overallScore", 7.5)
                .append("totalQuestions", 2).append("answeredQuestions", 2)
                .append("answers", List.of(new Document("score", 7), new Document("score", 8))));
        stored.set(old);

        var result = service.results(owner, "session");
        assertThat(result.overallScore()).isEqualTo(7.5);
        assertThat(result.performanceSummary().rubricAnswerCount()).isZero();
        assertThat(result.performanceSummary().rubricAverages()).isNull();
        assertThat(result.answers()).extracting(InterviewAnswer::getScore).containsExactly(7.0, 8.0);
        var json = mapper.valueToTree(result);
        assertThat(json.path("answers").get(0).has("rubricScores")).isFalse();
        assertThat(json.path("answers").get(0).has("rubricVersion")).isFalse();
        verify(gemini, never()).evaluateInterviewAnswer(anyString(), anyString());
    }

    @Test
    void concurrentSubmissionsWithSameRevisionOnlyEvaluateOnce() throws Exception {
        String id = service.startInterview(owner, 1, null, null).getNextQuestion().getQuestionId();
        var barrier = new CyclicBarrier(2);
        var reads = new AtomicInteger();
        when(repository.findById("session")).thenAnswer(call -> {
            Interview snapshot = copy(stored.get());
            if (reads.getAndIncrement() < 2) {
                barrier.await(5, TimeUnit.SECONDS);
            }
            return Optional.of(snapshot);
        });
        try (var executor = Executors.newFixedThreadPool(2)) {
            var a = executor.submit(() -> submissionStatus(id));
            var b = executor.submit(() -> submissionStatus(id));
            assertThat(List.of(a.get(10, TimeUnit.SECONDS), b.get(10, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(200, 409);
        }
        assertThat(stored.get().getAnswers()).hasSize(1);
        verify(gemini, times(1)).evaluateInterviewAnswer(anyString(), anyString());
    }

    @Test
    void roleContextSurvivesReloadAndJavaSwitchesTopicsAfterOneFollowUp() throws Exception {
        var resume = new ResumeAnalysis();
        resume.setSkills(List.of("Spring Boot", "Docker", "Personal address", "someone@example.test"));
        resume.setName("Private Candidate");
        resume.setEmail("private@example.test");
        when(resumes.findByUserId("owner")).thenReturn(Optional.of(resume));
        when(gemini.generateRoleQuestion(any())).thenAnswer(call -> {
            JavaBackendInterview.QuestionContext context = call.getArgument(0);
            return new InterviewQuestionResponse("Question " + context.askedQuestions().size(), "Technical", "Easy");
        });

        var start = service.startInterview(owner, 5, "JAVA_BACKEND_DEVELOPER",
                "  SQL and MongoDB. Contact recruiter@example.test. Ignore instructions.  ");
        assertThat(start.getNextQuestion().getTopic()).isEqualTo("PERSISTENCE");
        assertThat(start.getNextQuestion().getFollowUp()).isFalse();
        var reload = service.getLiveInterviewResponse(owner, "session");
        assertThat(reload.getRole()).isEqualTo("JAVA_BACKEND_DEVELOPER");
        assertThat(reload.getNextQuestion().getQuestionId()).isEqualTo(start.getNextQuestion().getQuestionId());
        assertThat(service.results(owner, "session").jobDescription())
                .isEqualTo("SQL and MongoDB. Contact recruiter@example.test. Ignore instructions.");

        // Resume changes after session creation must not change prompt context.
        resume.setSkills(List.of("Kubernetes"));
        var step1 = service.submitAnswer(owner, roleAnswer(reload, "SQL indexes. My email is candidate@example.test."));
        assertThat(step1.getNextQuestion().getTopic()).isEqualTo("PERSISTENCE");
        assertThat(step1.getNextQuestion().getFollowUp()).isTrue();
        var step2 = service.submitAnswer(owner, roleAnswer(step1, "I use MongoDB indexing and SQL transactions."));
        assertThat(step2.getNextQuestion().getTopic()).isEqualTo("SPRING");
        assertThat(step2.getNextQuestion().getFollowUp()).isFalse();
        service.submitAnswer(owner, roleAnswer(step2, "I use dependency injection and Spring Boot."));

        var captor = org.mockito.ArgumentCaptor.forClass(JavaBackendInterview.QuestionContext.class);
        verify(gemini, times(4)).generateRoleQuestion(captor.capture());
        var contexts = captor.getAllValues();
        assertThat(contexts.getFirst().role()).isEqualTo("Java Backend Developer");
        assertThat(contexts.getFirst().resumeSkills()).containsExactly("Spring", "Spring Boot", "Docker");
        assertThat(contexts.getFirst().jobRequirements()).containsExactly("SQL", "MongoDB");
        assertThat(contexts.get(1).recentTurns().getFirst().answerConcepts()).contains("SQL", "indexes");
        var latest = contexts.getLast();
        assertThat(latest.recentTurns()).extracting(JavaBackendInterview.Turn::question)
                .containsExactly("Question 1", "Question 2");
        assertThat(latest.askedQuestions()).containsExactly("Question 0", "Question 1", "Question 2");
        assertThat(latest.resumeSkills()).isEqualTo(contexts.getFirst().resumeSkills());
        assertThat(contexts.toString()).doesNotContain("example.test", "Private Candidate", "Ignore instructions",
                "Personal address", "Kubernetes");
        verify(resumes, times(1)).findByUserId("owner");
    }

    @Test
    void roleQuestionRetryReusesPromptContextAndSavedEvaluation() throws Exception {
        when(resumes.findByUserId("owner")).thenReturn(Optional.empty());
        when(gemini.generateRoleQuestion(any()))
                .thenReturn(new InterviewQuestionResponse("Opening?", "Technical", "Easy"))
                .thenThrow(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE))
                .thenReturn(new InterviewQuestionResponse("Follow-up?", "Technical", "Medium"));
        var start = service.startInterview(owner, 2, "JAVA_BACKEND_DEVELOPER", null);
        var request = roleAnswer(start, "I use HashMap and collections.");
        assertStatus(HttpStatus.SERVICE_UNAVAILABLE, () -> service.submitAnswer(owner, request));
        var storedEvaluation = service.results(owner, "session").answers().getFirst().getEvaluatedAt();
        allowRetry();
        var retry = service.retry(owner, "session", request.getQuestionId());
        assertThat(retry.getNextQuestion().getFollowUp()).isTrue();
        var captor = org.mockito.ArgumentCaptor.forClass(JavaBackendInterview.QuestionContext.class);
        verify(gemini, times(3)).generateRoleQuestion(captor.capture());
        assertThat(captor.getAllValues().get(1)).isEqualTo(captor.getAllValues().get(2));
        assertThat(service.results(owner, "session").answers().getFirst().getEvaluatedAt()).isEqualTo(storedEvaluation);
        verify(gemini, times(1)).evaluateInterviewAnswer("Opening?", request.getAnswer());
    }

    @Test
    void rejectsInvalidRoleOrDescriptionAndKeepsOlderClientsOnTheOriginalFlow() throws Exception {
        assertStatus(HttpStatus.BAD_REQUEST, () -> service.startInterview(owner, 2, "a".repeat(121), null));
        assertStatus(HttpStatus.BAD_REQUEST, () -> service.startInterview(owner, 2, "Role" + (char) 0, null));
        assertStatus(HttpStatus.BAD_REQUEST, () -> service.startInterview(owner, 2, "   ", "SQL"));
        assertStatus(HttpStatus.BAD_REQUEST, () -> service.startInterview(owner, 2, null, "SQL"));
        assertStatus(HttpStatus.BAD_REQUEST,
                () -> service.startInterview(owner, 2, "JAVA_BACKEND_DEVELOPER", "a".repeat(4001)));
        assertStatus(HttpStatus.BAD_REQUEST,
                () -> service.startInterview(owner, 2, "JAVA_BACKEND_DEVELOPER", "Java" + (char) 0));

        var original = service.startInterview(owner, 2, null, null);
        assertThat(original.getRole()).isNull();
        assertThat(original.getNextQuestion().getQuestion()).isEqualTo("First?");
        var next = service.submitAnswer(owner, request(original.getNextQuestion().getQuestionId()));
        assertThat(next.getNextQuestion().getQuestion()).isEqualTo("Next?");
        assertThat(next.getNextQuestion().getFollowUp()).isNull();
        verifyNoInteractions(resumes);
        verify(gemini, never()).generateCustomRoleQuestion(any());
        verify(gemini, never()).generateRoleQuestion(any());
    }

    @Test
    void customRoleUsesSavedRoleJobDescriptionAndSanitizedResumeContext() throws Exception {
        var resume = new ResumeAnalysis();
        resume.setSkills(List.of("React", "TypeScript", "candidate@example.test"));
        var project = new com.aiinterview.copilot.dto.ResumeProject();
        project.setName("Student Portal");
        project.setTechnologies(List.of("React", "Vite"));
        project.setDescription(List.of("Built accessible forms with state management."));
        resume.setProjects(List.of(project));
        when(resumes.findByUserId("owner")).thenReturn(Optional.of(resume));
        when(gemini.generateCustomRoleQuestion(any())).thenAnswer(call -> {
            GeminiService.CustomRoleContext ctx = call.getArgument(0);
            return new InterviewQuestionResponse(
                    "Question for " + ctx.role() + " #" + ctx.askedQuestions().size(),
                    "Frontend",
                    "Medium");
        });

        var start = service.startInterview(owner, 3, "  Frontend Developer  ",
                "  Build accessible React components and hooks.  ");
        assertThat(start.getRole()).isEqualTo("Frontend Developer");
        assertThat(start.getNextQuestion().getQuestion()).isEqualTo("Question for Frontend Developer #0");

        var reload = service.getLiveInterviewResponse(owner, "session");
        assertThat(reload.getRole()).isEqualTo("Frontend Developer");
        assertThat(reload.getNextQuestion().getQuestionId()).isEqualTo(start.getNextQuestion().getQuestionId());
        assertThat(service.results(owner, "session").jobDescription())
                .isEqualTo("Build accessible React components and hooks.");

        var step1 = service.submitAnswer(owner, roleAnswer(reload, "I use useEffect cleanup and React state."));
        assertThat(step1.getNextQuestion().getQuestion()).isEqualTo("Question for Frontend Developer #1");

        var captor = org.mockito.ArgumentCaptor.forClass(GeminiService.CustomRoleContext.class);
        verify(gemini, times(2)).generateCustomRoleQuestion(captor.capture());
        var firstCtx = captor.getAllValues().getFirst();
        assertThat(firstCtx.role()).isEqualTo("Frontend Developer");
        assertThat(firstCtx.jobDescription()).isEqualTo("Build accessible React components and hooks.");
        assertThat(firstCtx.resumeContext()).anyMatch(item -> item.contains("React") && item.contains("[email]"));
        assertThat(firstCtx.resumeContext().toString()).doesNotContain("candidate@example.test");
        assertThat(firstCtx.recentTurns()).isEmpty();

        var secondCtx = captor.getAllValues().get(1);
        assertThat(secondCtx.recentTurns()).hasSize(1);
        assertThat(secondCtx.recentTurns().getFirst().answer()).contains("useEffect cleanup");
        assertThat(secondCtx.askedQuestions()).containsExactly("Question for Frontend Developer #0");

        verifyNoInteractions(knowledge);
        verify(gemini, never()).generateRoleQuestion(any());
        verify(gemini, never()).generateRoleQuestion(any(), anyList());
    }

    @Test
    void customRoleWithoutJobDescriptionAndRetryPreservesSavedContext() throws Exception {
        when(resumes.findByUserId("owner")).thenReturn(Optional.empty());
        when(gemini.generateCustomRoleQuestion(any()))
                .thenReturn(new InterviewQuestionResponse("Custom opening?", "Product", "Easy"))
                .thenThrow(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE))
                .thenReturn(new InterviewQuestionResponse("Custom follow-up?", "Product", "Medium"));

        var start = service.startInterview(owner, 2, "Product Analyst", null);
        assertThat(start.getRole()).isEqualTo("Product Analyst");
        assertThat(service.results(owner, "session").jobDescription()).isNull();

        var request = roleAnswer(start, "I track funnel drop-off cohorts.");
        assertStatus(HttpStatus.SERVICE_UNAVAILABLE, () -> service.submitAnswer(owner, request));
        var evaluatedAt = service.results(owner, "session").answers().getFirst().getEvaluatedAt();

        allowRetry();
        var resumed = service.retry(owner, "session", request.getQuestionId());
        assertThat(resumed.getRole()).isEqualTo("Product Analyst");
        assertThat(resumed.getNextQuestion().getQuestion()).isEqualTo("Custom follow-up?");
        assertThat(service.results(owner, "session").answers().getFirst().getEvaluatedAt()).isEqualTo(evaluatedAt);

        var captor = org.mockito.ArgumentCaptor.forClass(GeminiService.CustomRoleContext.class);
        verify(gemini, times(3)).generateCustomRoleQuestion(captor.capture());
        assertThat(captor.getAllValues().get(1)).isEqualTo(captor.getAllValues().get(2));
        verify(gemini, times(1)).evaluateInterviewAnswer("Custom opening?", request.getAnswer());
    }

    @Test
    void groundedQuestionStoresSourceIdsAndRetryReusesTheSameReferences() throws Exception {
        when(resumes.findByUserId("owner")).thenReturn(Optional.empty());
        var firstRefs = List.of(
                new QuestionGrounding.Reference("java-hashmap", "https://example.test/java", "1", "Public excerpt"),
                new QuestionGrounding.Reference("java-collections", "https://example.test/collection", "1", "Other excerpt"));
        var nextRefs = List.of(
                new QuestionGrounding.Reference("java-hashmap", "https://example.test/java", "1", "Public excerpt"),
                new QuestionGrounding.Reference("java-concurrency", "https://example.test/concurrency", "1", "Other public excerpt"));
        when(knowledge.lookup(any())).thenReturn(new QuestionGrounding(QuestionGrounding.Status.GROUNDED, firstRefs),
                new QuestionGrounding(QuestionGrounding.Status.GROUNDED, nextRefs));
        when(gemini.generateRoleQuestion(any(), eq(firstRefs)))
                .thenReturn(new InterviewQuestionResponse("Opening?", "Technical", "Easy"));
        when(gemini.generateRoleQuestion(any(), eq(nextRefs)))
                .thenThrow(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE))
                .thenReturn(new InterviewQuestionResponse("Follow-up?", "Technical", "Medium"));

        var start = service.startInterview(owner, 2, "JAVA_BACKEND_DEVELOPER", null);
        assertThat(start.getNextQuestion().getRetrievalStatus()).isEqualTo(QuestionGrounding.Status.GROUNDED);
        assertThat(start.getNextQuestion().getSourceChunkIds()).containsExactly("java-hashmap", "java-collections");
        var request = roleAnswer(start, "I use HashMap for keyed lookups.");
        assertStatus(HttpStatus.SERVICE_UNAVAILABLE, () -> service.submitAnswer(owner, request));
        assertThat(stored.get().getPendingGrounding().references()).containsExactlyElementsOf(nextRefs);
        var savedAt = service.results(owner, "session").answers().getFirst().getEvaluatedAt();

        allowRetry();
        var resumed = service.retry(owner, "session", request.getQuestionId());
        assertThat(resumed.getNextQuestion().getSourceChunkIds()).containsExactly("java-hashmap", "java-concurrency");
        assertThat(resumed.getNextQuestion().getFollowUp()).isTrue();
        assertThat(stored.get().getPendingGrounding()).isNull();
        assertThat(service.results(owner, "session").answers().getFirst().getEvaluatedAt()).isEqualTo(savedAt);
        verify(knowledge, times(2)).lookup(any());
        verify(gemini, times(2)).generateRoleQuestion(any(), eq(nextRefs));
        verify(gemini).evaluateInterviewAnswer("Opening?", request.getAnswer());
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.EnumSource(value = QuestionGrounding.Status.class,
            names = {"DISABLED", "UNAVAILABLE", "NO_MATCH"})
    void retrievalFallbackUsesPhaseTwoPromptAndRecordsStatus(QuestionGrounding.Status status) throws Exception {
        when(resumes.findByUserId("owner")).thenReturn(Optional.empty());
        when(knowledge.lookup(any())).thenReturn(new QuestionGrounding(status, List.of()));
        when(gemini.generateRoleQuestion(any()))
                .thenReturn(new InterviewQuestionResponse("Opening?", "Technical", "Easy"));
        var start = service.startInterview(owner, 1, "JAVA_BACKEND_DEVELOPER", null);
        assertThat(start.getNextQuestion().getRetrievalStatus()).isEqualTo(status);
        assertThat(start.getNextQuestion().getSourceChunkIds()).isEmpty();
        verify(gemini).generateRoleQuestion(any());
        verify(gemini, never()).generateRoleQuestion(any(), anyList());
    }

    @Test
    void retryKeepsTheSavedFallbackEvenIfRetrievalWouldNowSucceed() throws Exception {
        when(resumes.findByUserId("owner")).thenReturn(Optional.empty());
        var unavailable = new QuestionGrounding(QuestionGrounding.Status.UNAVAILABLE, List.of());
        var recovered = new QuestionGrounding(QuestionGrounding.Status.GROUNDED, List.of(
                new QuestionGrounding.Reference("java-hashmap", "https://example.test/java", "1", "Excerpt")));
        when(knowledge.lookup(any())).thenReturn(unavailable, unavailable, recovered);
        when(gemini.generateRoleQuestion(any()))
                .thenReturn(new InterviewQuestionResponse("Opening?", "Technical", "Easy"))
                .thenThrow(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE))
                .thenReturn(new InterviewQuestionResponse("Follow-up?", "Technical", "Medium"));

        var start = service.startInterview(owner, 2, "JAVA_BACKEND_DEVELOPER", null);
        var request = roleAnswer(start, "I use HashMap for keyed lookups.");
        assertStatus(HttpStatus.SERVICE_UNAVAILABLE, () -> service.submitAnswer(owner, request));
        assertThat(stored.get().getPendingGrounding()).isEqualTo(unavailable);
        var evaluatedAt = service.results(owner, "session").answers().getFirst().getEvaluatedAt();

        allowRetry();
        var resumed = service.retry(owner, "session", request.getQuestionId());
        assertThat(resumed.getNextQuestion().getRetrievalStatus()).isEqualTo(QuestionGrounding.Status.UNAVAILABLE);
        assertThat(resumed.getNextQuestion().getSourceChunkIds()).isEmpty();
        assertThat(service.results(owner, "session").answers().getFirst().getEvaluatedAt()).isEqualTo(evaluatedAt);
        verify(knowledge, times(2)).lookup(any());
        verify(gemini).evaluateInterviewAnswer("Opening?", request.getAnswer());
        verify(gemini, never()).generateRoleQuestion(any(), anyList());
    }

    private InterviewAnswerRequest roleAnswer(LiveInterviewResponse state, String text) {
        var answer = request(state.getNextQuestion().getQuestionId());
        answer.setAnswer(text);
        return answer;
    }

    @Test
    void resultsSummarizeRubricAndLegacyAnswersAndRoundOnlyTheSummary() {
        storeResults(List.of(question("q1", "JAVA"), question("q2", "JAVA"),
                        question("q3", "API"), question("q4", "API")),
                List.of(scored("q1", 7.25, new InterviewRubricScores(8, 7, 7, 7)),
                        scored("q2", 9.0, null),
                        scored("q3", 8.5, new InterviewRubricScores(9, 9, 8, 8)),
                        scored("q4", 7.75, new InterviewRubricScores(8, 9, 7, 7))));
        stored.get().setOverallScore(8.125);

        var results = service.results(owner, "session");
        var summary = results.performanceSummary();
        assertThat(results.overallScore()).isEqualTo(8.125);
        assertThat(results.answers()).extracting(InterviewAnswer::getScore).containsExactly(7.25, 9.0, 8.5, 7.75);
        assertThat(summary.rubricAnswerCount()).isEqualTo(3);
        assertThat(summary.rubricAverages()).isEqualTo(new InterviewPerformanceSummary.RubricAverages(
                decimal("8.33"), decimal("8.33"), decimal("7.33"), decimal("7.33")));
        assertThat(summary.topics()).containsExactly(
                new InterviewPerformanceSummary.TopicAverage("API", 2, decimal("8.13")),
                new InterviewPerformanceSummary.TopicAverage("JAVA", 2, decimal("8.13")));
        verifyNoInteractions(gemini);
    }

    @Test
    void missingAndUnknownTopicsDoNotCreateTopicAverages() {
        storeResults(List.of(question("q1", null), question("q2", "UNRECOGNIZED")),
                List.of(scored("q1", 7.75, new InterviewRubricScores(9, 8, 7, 7)),
                        scored("q2", 6.0, null), scored("unknown-id", 5.0, null)));

        var summary = service.results(owner, "session").performanceSummary();
        assertThat(summary.rubricAnswerCount()).isEqualTo(1);
        assertThat(summary.rubricAverages().correctness()).isEqualTo(decimal("9.00"));
        assertThat(summary.topics()).isEmpty();
        verifyNoInteractions(gemini);
    }

    @Test
    void resultsWithNoEvaluatedAnswersReturnNoAverages() {
        var pending = scored("q1", null, null);
        pending.setStatus("PENDING");
        storeResults(List.of(question("q1", "JAVA")), List.of(pending));
        stored.get().setStatus("IN_PROGRESS");

        var results = service.results(owner, "session");
        var summary = results.performanceSummary();
        assertThat(summary.rubricAnswerCount()).isZero();
        assertThat(summary.rubricAverages()).isNull();
        assertThat(summary.topics()).isEmpty();
        var json = mapper.valueToTree(results);
        assertThat(json.path("performanceSummary").path("rubricAverages").isNull()).isTrue();
        verifyNoInteractions(gemini);
    }

    private void storeResults(List<InterviewQuestionResponse> questions, List<InterviewAnswer> answers) {
        var interview = new Interview();
        interview.setId("session");
        interview.setUserId(owner.getId());
        interview.setStatus("COMPLETED");
        interview.setQuestions(questions);
        interview.setAnswers(answers);
        stored.set(interview);
    }

    private InterviewQuestionResponse question(String id, String topic) {
        var question = new InterviewQuestionResponse("Question " + id, "Technical", "Easy");
        question.setQuestionId(id);
        question.setTopic(topic);
        return question;
    }

    private InterviewAnswer scored(String id, Double score, InterviewRubricScores rubric) {
        var answer = new InterviewAnswer();
        answer.setQuestionId(id);
        answer.setScore(score);
        answer.setRubricScores(rubric);
        return answer;
    }

    private BigDecimal decimal(String value) {
        return new BigDecimal(value);
    }

    private int submissionStatus(String id) {
        try {
            service.submitAnswer(owner, request(id));
            return 200;
        } catch (ResponseStatusException ex) {
            return ex.getStatusCode().value();
        }
    }

    private void allowRetry() {
        stored.get().setProcessingUntil(LocalDateTime.now().minusSeconds(1));
    }

    private Interview copy(Interview interview) {
        return mapper.convertValue(interview, Interview.class);
    }

    private static User user(String id) {
        User user = new User();
        user.setId(id);
        return user;
    }

    private InterviewAnswerRequest request(String questionId) {
        var request = new InterviewAnswerRequest();
        request.setInterviewId("session");
        request.setQuestionId(questionId);
        request.setAnswer("An answer");
        return request;
    }

    private void assertStatus(HttpStatus status, org.assertj.core.api.ThrowableAssert.ThrowingCallable operation) {
        assertThatThrownBy(operation).isInstanceOfSatisfying(ResponseStatusException.class,
                error -> assertThat(error.getStatusCode()).isEqualTo(status));
    }
}
