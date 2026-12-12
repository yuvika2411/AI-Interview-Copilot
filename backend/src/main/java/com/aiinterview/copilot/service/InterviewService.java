package com.aiinterview.copilot.service;

import com.aiinterview.copilot.dto.*;
import com.aiinterview.copilot.entity.Interview;
import com.aiinterview.copilot.entity.InterviewAnswer;
import com.aiinterview.copilot.entity.User;
import com.aiinterview.copilot.entity.QuestionGrounding;
import com.aiinterview.copilot.entity.QuestionGrounding.Reference;
import com.aiinterview.copilot.repository.InterviewRepository;
import com.aiinterview.copilot.repository.ResumeAnalysisRepository;
import com.aiinterview.copilot.entity.ResumeAnalysis;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.DoubleSummaryStatistics;
import java.util.HashMap;
import java.util.List;
import java.util.TreeMap;
import java.util.UUID;

@Service
public class InterviewService {
    private static final String IN_PROGRESS = "IN_PROGRESS";
    private static final String COMPLETED = "COMPLETED";
    private static final String ABANDONED = "ABANDONED";
    private static final String PENDING = "PENDING";
    private static final String EVALUATED = "EVALUATED";
    private static final String ANSWERED = "ANSWERED";
    private static final int QUESTION_SECONDS = 120;
    private static final int LEASE_SECONDS = 90;
    private static final int RETRY_SECONDS = 5;

    private final InterviewRepository interviewRepository;
    private final GeminiService geminiService;
    private final MongoTemplate mongoTemplate;
    private final ResumeAnalysisRepository resumeAnalysisRepository;
    private final KnowledgeRetrievalService knowledge;

    public InterviewService(InterviewRepository interviewRepository, GeminiService geminiService,
                            MongoTemplate mongoTemplate, ResumeAnalysisRepository resumeAnalysisRepository,
                            KnowledgeRetrievalService knowledge) {
        this.interviewRepository = interviewRepository;
        this.geminiService = geminiService;
        this.mongoTemplate = mongoTemplate;
        this.resumeAnalysisRepository = resumeAnalysisRepository;
        this.knowledge = knowledge;
    }

    public LiveInterviewResponse startInterview(User user, int totalQuestions, String role, String jobDescription) {
        if (totalQuestions < 1 || totalQuestions > 20) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Total questions must be between 1 and 20");
        }

        Interview interview = new Interview();
        interview.setUserId(user.getId());
        configureRole(interview, role, jobDescription);
        interview.setTotalQuestions(totalQuestions);
        interview.setStatus(IN_PROGRESS);
        interview.setRevision(0L);
        interview.setQuestions(new ArrayList<>());
        interview.setAnswers(new ArrayList<>());
        interview.getQuestions().add(role == null ? newQuestion(geminiService.generateFirstInterviewQuestion())
                : firstRoleQuestion(interview));
        interview.setStartedAt(now());
        interview.setQuestionStartedAt(interview.getStartedAt());
        return live(interviewRepository.insert(interview));
    }

    private void configureRole(Interview interview, String role, String description) {
        if (description != null && (description.length() > 4000 || description.chars()
                .anyMatch(ch -> Character.isISOControl(ch) && ch != '\n' && ch != '\r' && ch != '\t'))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid job description");
        }
        String jobDescription = description == null || description.isBlank() ? null : description.strip();
        if (role == null && jobDescription == null) {
            return;
        }
        if (!JavaBackendInterview.ROLE.equals(role)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select JAVA_BACKEND_DEVELOPER");
        }
        var skills = resumeAnalysisRepository.findByUserId(interview.getUserId())
                .map(ResumeAnalysis::getSkills).orElse(List.of());
        interview.setRole(role);
        interview.setJobDescription(jobDescription);
        interview.setRoleResumeSkills(JavaBackendInterview.relevantSkills(skills));
    }

    private InterviewQuestionResponse firstRoleQuestion(Interview interview) {
        try {
            var context = JavaBackendInterview.context(interview);
            return roleQuestion(context, knowledge.lookup(context));
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Could not generate the first question");
        }
    }

    private InterviewQuestionResponse roleQuestion(JavaBackendInterview.QuestionContext context, QuestionGrounding grounding)
            throws IOException {
        var question = grounding.references().isEmpty()
                ? geminiService.generateRoleQuestion(context)
                : geminiService.generateRoleQuestion(context, grounding.references());
        question.setTopic(context.topic());
        question.setFollowUp(context.followUp());
        question.setRetrievalStatus(grounding.status());
        question.setSourceChunkIds(grounding.references().stream().map(Reference::id).toList());
        return newQuestion(question);
    }

    private InterviewQuestionResponse nextRoleQuestion(Interview interview) throws IOException {
        var context = JavaBackendInterview.context(interview);
        if (interview.getPendingGrounding() == null) {
            interview.setPendingGrounding(knowledge.lookup(context));
            interview.setProcessingUntil(now().plusSeconds(LEASE_SECONDS));
            saveProgress(interview);
        }
        return roleQuestion(context, interview.getPendingGrounding());
    }


    public LiveInterviewResponse submitAnswer(User user, InterviewAnswerRequest request) {
        Interview interview = expireIfNeeded(load(user, request.getInterviewId()));
        requireActiveQuestion(interview, request.getQuestionId());
        if (pendingAnswer(interview) != null || deadline(interview) == null) {
            throw conflict("This question already has a submission");
        }
        LocalDateTime acceptedAt = now();
        if (!acceptedAt.isBefore(deadline(interview))) {
            expireIfNeeded(interview);
            throw conflict("The question has expired");
        }

        InterviewAnswer answer = new InterviewAnswer();
        answer.setQuestionId(request.getQuestionId());
        answer.setQuestion(currentQuestion(interview).getQuestion());
        answer.setAnswer(request.getAnswer());
        answer.setSubmittedAt(acceptedAt);
        answer.setStatus(PENDING);
        interview.getAnswers().add(answer);
        interview.setAnsweredQuestions(interview.getAnsweredQuestions() + 1);
        interview.setProcessingUntil(acceptedAt.plusSeconds(LEASE_SECONDS));
        saveProgress(interview);
        return process(interview, answer);
    }

    public LiveInterviewResponse retry(User user, String interviewId, String questionId) {
        Interview interview = load(user, interviewId);
        requireActiveQuestion(interview, questionId);
        InterviewAnswer answer = pendingAnswer(interview);
        if (answer == null) {
            throw conflict("There is no accepted answer to retry");
        }

        LocalDateTime now = now();
        if (interview.getProcessingUntil() != null && now.isBefore(interview.getProcessingUntil())) {
            throw conflict("Processing is in progress or cooling down");
        }
        interview.setProcessingUntil(now.plusSeconds(LEASE_SECONDS));
        saveProgress(interview);
        return process(interview, answer);
    }

    public LiveInterviewResponse getLiveInterviewResponse(User user, String interviewId) {
        return live(expireIfNeeded(load(user, interviewId)));
    }

    public LiveInterviewResponse abandon(User user, String interviewId) {
        Interview interview = expireIfNeeded(load(user, interviewId));
        if (ABANDONED.equals(interview.getStatus())) {
            return live(interview);
        }
        if (!IN_PROGRESS.equals(interview.getStatus())) {
            throw conflict("A completed interview cannot be abandoned");
        }
        markAbandoned(interview, "USER_ABANDONED");
        saveProgress(interview);
        return live(interview);
    }

    public Slice<InterviewHistoryEntry> history(User user, int page, int size) {
        if (page < 0 || size < 1 || size > 50) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page must be non-negative and size must be 1 to 50");
        }
        var paging = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "startedAt", "id"));
        return interviewRepository.findAllByUserId(user.getId(), paging).map(stored -> {
            normalizeLegacyQuestions(stored);
            Interview interview = expireIfNeeded(stored);
            return new InterviewHistoryEntry(interview.getId(), interview.getStatus(), interview.getStartedAt(),
                        interview.getCompletedAt(), interview.getAbandonedAt(), interview.getTotalQuestions(),
                        interview.getAnsweredQuestions(), interview.getOverallScore(), interview.getRole());
        });
    }

    public InterviewResultsResponse results(User user, String interviewId) {
        Interview interview = expireIfNeeded(load(user, interviewId));
        return new InterviewResultsResponse(interview.getId(), interview.getStatus(), interview.getStartedAt(),
                interview.getCompletedAt(), interview.getAbandonedAt(), interview.getAbandonReason(),
                interview.getTotalQuestions(), interview.getAnsweredQuestions(), interview.getOverallScore(),
                interview.getQuestions(), interview.getAnswers(), interview.getRole(), interview.getJobDescription(),
                summarizePerformance(interview));
    }

    private InterviewPerformanceSummary summarizePerformance(Interview interview) {
        var rubricScores = interview.getAnswers().stream()
                .filter(answer -> answer.getScore() != null)
                .map(InterviewAnswer::getRubricScores)
                .filter(rubric -> rubric != null && rubric.correctness() != null && rubric.relevance() != null
                        && rubric.clarity() != null && rubric.completeness() != null)
                .toList();
        int count = rubricScores.size();
        var averages = count == 0 ? null : new InterviewPerformanceSummary.RubricAverages(
                roundedMean(rubricScores.stream().mapToInt(InterviewRubricScores::correctness).sum(), count),
                roundedMean(rubricScores.stream().mapToInt(InterviewRubricScores::relevance).sum(), count),
                roundedMean(rubricScores.stream().mapToInt(InterviewRubricScores::clarity).sum(), count),
                roundedMean(rubricScores.stream().mapToInt(InterviewRubricScores::completeness).sum(), count));

        var questionTopics = new HashMap<String, String>();
        for (var question : interview.getQuestions()) {
            if (JavaBackendInterview.isTopic(question.getTopic())) {
                questionTopics.put(question.getQuestionId(), question.getTopic());
            }
        }
        var topicScores = new TreeMap<String, DoubleSummaryStatistics>();
        for (var answer : interview.getAnswers()) {
            String topic = questionTopics.get(answer.getQuestionId());
            if (topic != null && answer.getScore() != null) {
                topicScores.computeIfAbsent(topic, key -> new DoubleSummaryStatistics()).accept(answer.getScore());
            }
        }
        var topics = topicScores.entrySet().stream().map(entry -> {
            var stats = entry.getValue();
            return new InterviewPerformanceSummary.TopicAverage(entry.getKey(), stats.getCount(),
                    roundedMean(stats.getSum(), stats.getCount()));
        }).toList();
        return new InterviewPerformanceSummary(count, averages, topics);
    }

    private BigDecimal roundedMean(double sum, long count) {
        return BigDecimal.valueOf(sum).divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP);
    }

    private LiveInterviewResponse process(Interview interview, InterviewAnswer answer) {
        try {
            if (PENDING.equals(answer.getStatus())) {
                evaluate(answer);
                interview.setProcessingUntil(now().plusSeconds(LEASE_SECONDS));
                saveProgress(interview);
            }

            if (interview.getAnsweredQuestions() == interview.getTotalQuestions()) {
                interview.setOverallScore(interview.getAnswers().stream()
                        .mapToDouble(InterviewAnswer::getScore).average().orElse(0));
                interview.setStatus(COMPLETED);
                interview.setCompletedAt(now());
                interview.setQuestionStartedAt(null);
            } else {
                var next = interview.getRole() == null
                        ? newQuestion(geminiService.generateNextInterviewQuestion(answer.getQuestion(), answer.getAnswer()))
                        : nextRoleQuestion(interview);
                interview.getQuestions().add(next);
                interview.setPendingGrounding(null);
                interview.setCurrentQuestionIndex(interview.getCurrentQuestionIndex() + 1);
                interview.setQuestionStartedAt(now());
            }
            answer.setStatus(ANSWERED);
            interview.setProcessingUntil(null);
            saveProgress(interview);
            return live(interview);
        } catch (IOException ex) {
            releaseForRetry(interview);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Interview processing failed; retry the accepted answer");
        } catch (ResponseStatusException ex) {
            if (ex.getStatusCode().is5xxServerError()) {
                releaseForRetry(interview);
            }
            throw ex;
        }
    }

    private void evaluate(InterviewAnswer answer) throws IOException {
        var evaluation = geminiService.evaluateInterviewAnswer(answer.getQuestion(), answer.getAnswer());
        InterviewRubricScores rubric = evaluation.getRubricScores();
        answer.setScore(rubric.average());
        answer.setRubricScores(rubric);
        answer.setRubricVersion(InterviewRubricScores.VERSION);
        answer.setStrengths(evaluation.getStrengths());
        answer.setWeaknesses(evaluation.getWeaknesses());
        answer.setFeedback(evaluation.getFeedback());
        answer.setImprovedAnswer(evaluation.getImprovedAnswer());
        answer.setEvaluatedAt(now());
        answer.setStatus(EVALUATED);
    }

    private void releaseForRetry(Interview interview) {
        interview.setProcessingUntil(now().plusSeconds(RETRY_SECONDS));
        saveProgress(interview);
    }

    private Interview load(User user, String interviewId) {
        Interview interview = interviewRepository.findById(interviewId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Interview not found"));
        if (!user.getId().equals(interview.getUserId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        normalizeLegacyQuestions(interview);
        return interview;
    }

    private void normalizeLegacyQuestions(Interview interview) {
        if (interview.getQuestions() == null) {
            interview.setQuestions(new ArrayList<>());
        }
        if (interview.getAnswers() == null) {
            interview.setAnswers(new ArrayList<>());
        }
        for (int i = 0; i < interview.getQuestions().size(); i++) {
            var question = interview.getQuestions().get(i);
            if (question.getQuestionId() == null) {
                question.setQuestionId(UUID.nameUUIDFromBytes(
                        (interview.getId() + ":" + i).getBytes(StandardCharsets.UTF_8)).toString());
            }
            if (i < interview.getAnswers().size() && interview.getAnswers().get(i).getQuestionId() == null) {
                interview.getAnswers().get(i).setQuestionId(question.getQuestionId());
            }
        }
    }

    private void saveProgress(Interview interview) {
        Long revision = interview.getRevision();
        long nextRevision = revision == null ? 1L : revision + 1;
        Query query = Query.query(Criteria.where("id").is(interview.getId())
                .and("userId").is(interview.getUserId()).and("revision").is(revision));
        Update update = new Update().set("revision", nextRevision)
                .set("questions", interview.getQuestions()).set("answers", interview.getAnswers())
                .set("currentQuestionIndex", interview.getCurrentQuestionIndex())
                .set("questionStartedAt", interview.getQuestionStartedAt())
                .set("answeredQuestions", interview.getAnsweredQuestions()).set("overallScore", interview.getOverallScore())
                .set("status", interview.getStatus()).set("completedAt", interview.getCompletedAt())
                .set("abandonedAt", interview.getAbandonedAt()).set("abandonReason", interview.getAbandonReason())
                .set("processingUntil", interview.getProcessingUntil())
                .set("pendingGrounding", interview.getPendingGrounding());
        if (mongoTemplate.updateFirst(query, update, Interview.class).getMatchedCount() != 1) {
            throw conflict("Interview changed; reload its current state");
        }
        interview.setRevision(nextRevision);
    }

    private Interview expireIfNeeded(Interview interview) {
        LocalDateTime deadline = deadline(interview);
        if (IN_PROGRESS.equals(interview.getStatus()) && pendingAnswer(interview) == null
                && deadline != null && !now().isBefore(deadline)) {
            markAbandoned(interview, "QUESTION_EXPIRED");
            saveProgress(interview);
        }
        return interview;
    }

    private void markAbandoned(Interview interview, String reason) {
        interview.setStatus(ABANDONED);
        interview.setAbandonedAt(now());
        interview.setAbandonReason(reason);
        interview.setPendingGrounding(null);
        interview.setQuestionStartedAt(null);
        interview.setProcessingUntil(null);
    }

    private void requireActiveQuestion(Interview interview, String questionId) {
        var current = currentQuestion(interview);
        if (!IN_PROGRESS.equals(interview.getStatus()) || current == null
                || !current.getQuestionId().equals(questionId)) {
            throw conflict("This question is no longer active");
        }
    }

    private InterviewQuestionResponse currentQuestion(Interview interview) {
        int index = interview.getCurrentQuestionIndex();
        return index >= 0 && index < interview.getQuestions().size() ? interview.getQuestions().get(index) : null;
    }

    private InterviewAnswer pendingAnswer(Interview interview) {
        int index = interview.getCurrentQuestionIndex();
        if (index < 0 || index >= interview.getAnswers().size()) {
            return null;
        }
        InterviewAnswer answer = interview.getAnswers().get(index);
        return PENDING.equals(answer.getStatus()) || EVALUATED.equals(answer.getStatus()) ? answer : null;
    }

    private LocalDateTime now() {
        return LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS);
    }

    private LocalDateTime deadline(Interview interview) {
        return interview.getQuestionStartedAt() == null ? null
                : interview.getQuestionStartedAt().plusSeconds(QUESTION_SECONDS);
    }

    private InterviewQuestionResponse newQuestion(InterviewQuestionResponse question) {
        question.setQuestionId(UUID.randomUUID().toString());
        return question;
    }

    private LiveInterviewResponse live(Interview interview) {
        boolean active = IN_PROGRESS.equals(interview.getStatus());
        InterviewAnswer pending = active ? pendingAnswer(interview) : null;
        return new LiveInterviewResponse(interview.getId(), interview.getStatus(), interview.getAnsweredQuestions(),
                interview.getTotalQuestions(), active && pending == null ? currentQuestion(interview) : null,
                active && pending == null ? deadlineInstant(deadline(interview)) : null,
                pending == null ? null : pending.getQuestionId(), pending == null ? null : pending.getStatus(),
                pending == null ? null : deadlineInstant(interview.getProcessingUntil()),
                interview.getAbandonReason(), interview.getRole());
    }

    private Instant deadlineInstant(LocalDateTime deadline) {
        // Session arithmetic and MongoDB's LocalDateTime conversion use the server's default zone.
        return deadline == null ? null : deadline.atZone(ZoneId.systemDefault()).toInstant();
    }

    private ResponseStatusException conflict(String reason) {
        return new ResponseStatusException(HttpStatus.CONFLICT, reason);
    }
}
