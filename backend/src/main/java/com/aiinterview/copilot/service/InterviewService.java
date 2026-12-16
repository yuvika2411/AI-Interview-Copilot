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
    private final CodingJudge judge;

    public InterviewService(InterviewRepository interviewRepository, GeminiService geminiService,
                            MongoTemplate mongoTemplate, ResumeAnalysisRepository resumeAnalysisRepository,
                            KnowledgeRetrievalService knowledge, CodingJudge judge) {
        this.interviewRepository = interviewRepository;
        this.geminiService = geminiService;
        this.mongoTemplate = mongoTemplate;
        this.resumeAnalysisRepository = resumeAnalysisRepository;
        this.knowledge = knowledge;
        this.judge = judge;
    }

    public LiveInterviewResponse startInterview(User user, int totalQuestions, String role, String jobDescription) {
        return startInterview(user, totalQuestions, role, jobDescription, null, true, null, false, null);
    }

    public LiveInterviewResponse startInterview(User user, int totalQuestions, String role, String jobDescription,
                                                InterviewRound round, boolean useResume, CodingPractice.Mode mode, boolean proctored, String focus) {
        return startInterview(user, totalQuestions, role, jobDescription, round, useResume, mode, proctored, focus, null);
    }

    public LiveInterviewResponse startInterview(User user, int totalQuestions, String role, String jobDescription,
                                                InterviewRound round, boolean useResume, CodingPractice.Mode mode,
                                                boolean proctored, String focus, com.aiinterview.copilot.dto.InterviewDifficulty difficulty) {
        if (totalQuestions < 1 || totalQuestions > 20) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Total questions must be between 1 and 20");
        }

        Interview interview = new Interview();
        interview.setUserId(user.getId());
        interview.setRound(round);
        interview.setDifficulty(difficulty);
        interview.setProctored(proctored);
        interview.setFocus(focus == null ? null : focus.strip());
        if (mode != null) {
            if (round != InterviewRound.TECHNICAL) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Question mix is available for Technical only");
            }
            List<CodingPractice.Kind> plan;
            try {
                plan = CodingPractice.plan(mode, totalQuestions);
            } catch (IllegalArgumentException ex) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
            }
            long codingCount = plan.stream().filter(kind -> kind == CodingPractice.Kind.CODING).count();
            if (codingCount > CodingProblems.count()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use up to two coding problems per interview");
            }
            if (codingCount > 0 && !codingAvailable()) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "The isolated code runner is unavailable");
            }
            interview.setQuestionPlan(plan);
        }
        configureRole(user, interview, role, jobDescription, useResume);
        interview.setTotalQuestions(totalQuestions);
        interview.setStatus(IN_PROGRESS);
        interview.setRevision(0L);
        interview.setQuestions(new ArrayList<>());
        interview.setAnswers(new ArrayList<>());
        if (isCoding(interview, 0)) {
            interview.getQuestions().add(codingQuestion(interview, 0));
        } else interview.getQuestions().add(interview.getRole() == null && round == null && difficulty == null
                ? newQuestion(geminiService.generateFirstInterviewQuestion())
                : usesJavaGrounding(interview)
                    ? firstRoleQuestion(interview)
                    : firstCustomRoleQuestion(interview));
        interview.setStartedAt(now());
        interview.setQuestionStartedAt(interview.getStartedAt());
        return live(interviewRepository.insert(interview));
    }

    private void configureRole(User user, Interview interview, String role, String description, boolean useResume) {
        if (description != null && (description.length() > 4000 || description.chars()
                .anyMatch(ch -> Character.isISOControl(ch) && ch != '\n' && ch != '\r' && ch != '\t'))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid job description");
        }
        if (role != null && role.chars().anyMatch(Character::isISOControl)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid target role");
        }
        String normalizedRole = role == null || role.isBlank() ? null : role.strip();
        if (normalizedRole != null && normalizedRole.length() > 120) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Target role must be 120 characters or fewer");
        }
        String jobDescription = description == null || description.isBlank() ? null : description.strip();
        if (normalizedRole == null && jobDescription == null && interview.getRound() == null && interview.getDifficulty() == null) {
            return;
        }
        if (normalizedRole == null && jobDescription != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select a target role before adding a job description");
        }
        var analysis = useResume ? resumeAnalysisRepository.findByUserId(interview.getUserId()).filter(saved -> saved.isFor(user)) : java.util.Optional.<ResumeAnalysis>empty();
        if (normalizedRole != null && JavaBackendInterview.isJavaPreset(normalizedRole)) {
            var skills = analysis.map(saved -> saved.getConfirmedProfile() == null
                    ? saved.getSkills() : saved.getConfirmedProfile().getSkills()).orElse(List.of());
            interview.setRole(JavaBackendInterview.ROLE);
            interview.setJobDescription(jobDescription);
            interview.setRoleResumeSkills(JavaBackendInterview.relevantSkills(skills));
            interview.setCustomResumeContext(analysis.map(InterviewService::customResumeContext).orElse(List.of()));
            return;
        }
        interview.setRole(normalizedRole);
        interview.setJobDescription(jobDescription);
        interview.setCustomResumeContext(analysis.map(InterviewService::customResumeContext).orElse(List.of()));
    }

    private static List<String> customResumeContext(ResumeAnalysis analysis) {
        if (analysis.getConfirmedProfile() != null) {
            var confirmed = analysis.getConfirmedProfile();
            var corrected = new ResumeAnalysis();
            corrected.setSkills(confirmed.getSkills());
            corrected.setProjects(confirmed.getProjects());
            corrected.setExperience(confirmed.getExperience());
            return customResumeContext(corrected);
        }
        List<String> context = new ArrayList<>();
        if (analysis.getSkills() != null && !analysis.getSkills().isEmpty()) {
            String skills = analysis.getSkills().stream()
                    .filter(s -> s != null && !s.isBlank())
                    .map(StudentPracticeService::context)
                    .limit(20)
                    .collect(java.util.stream.Collectors.joining(", "));
            if (!skills.isBlank()) {
                context.add(bound("Skills: " + skills, 300));
            }
        }
        if (analysis.getProjects() != null) {
            analysis.getProjects().stream().limit(4).forEach(project -> {
                if (project.getName() != null && !project.getName().isBlank()) {
                    String summary = "Project: " + StudentPracticeService.context(project.getName());
                    if (project.getTechnologies() != null && !project.getTechnologies().isEmpty()) {
                        summary += " (" + String.join(", ", project.getTechnologies().stream().limit(6).toList()) + ")";
                    }
                    context.add(bound(summary, 250));
                }
                if (project.getDescription() != null) {
                    project.getDescription().stream()
                            .filter(b -> b != null && !b.isBlank())
                            .limit(2)
                            .forEach(b -> context.add(bound("Project detail: " + StudentPracticeService.context(b), 250)));
                }
            });
        }
        if (analysis.getExperience() != null) {
            analysis.getExperience().stream().limit(4).forEach(exp -> {
                if (exp.getTitle() != null && !exp.getTitle().isBlank()) {
                    context.add(bound("Experience: " + StudentPracticeService.context(exp.getTitle()), 200));
                }
                if (exp.getDescription() != null) {
                    exp.getDescription().stream()
                            .filter(b -> b != null && !b.isBlank())
                            .limit(2)
                            .forEach(b -> context.add(bound("Experience detail: " + StudentPracticeService.context(b), 250)));
                }
            });
        }
        return context.stream().limit(15).toList();
    }

    private static String bound(String text, int max) {
        if (text == null) return "";
        return text.length() <= max ? text : text.substring(0, max);
    }

    public void recordProctoredEvent(User user, String id, ProctoredEvent event) {
        var interview = load(user, id);
        if (!interview.isProctored() || !IN_PROGRESS.equals(interview.getStatus())) return;
        var query = Query.query(Criteria.where("id").is(id).and("userId").is(user.getId()).and("status").is(IN_PROGRESS)
                .and("proctoredEvents.id").ne(event.id()).and("proctoredEvents.99").exists(false));
        var recorded = new ProctoredEvent.Recorded(event.id(), event.signals().stream().distinct().toList(), Instant.now());
        mongoTemplate.updateFirst(query, new Update().push("proctoredEvents", recorded), Interview.class);
    }

    public boolean codingAvailable() { return judge.available(); }

    public CodingPractice.Result runSamples(User user, String id, String questionId, String code) {
        var interview = expireIfNeeded(load(user, id));
        requireActiveQuestion(interview, questionId);
        var problem = currentQuestion(interview).getCodingProblem();
        if (problem == null || pendingAnswer(interview) != null) {
            throw conflict("Samples can only run for an unanswered coding question");
        }
        return judge.run(user.getId(), problem, code, true);
    }

    private boolean isCoding(Interview interview, int index) {
        return interview.getQuestionPlan() != null && interview.getQuestionPlan().get(index) == CodingPractice.Kind.CODING;
    }

    private InterviewQuestionResponse codingQuestion(Interview interview, int index) {
        int problemIndex = (int) interview.getQuestionPlan().subList(0, index).stream()
                .filter(kind -> kind == CodingPractice.Kind.CODING).count();
        var problem = CodingProblems.problem(problemIndex);
        var question = newQuestion(new InterviewQuestionResponse(problem.title(), "Coding", "Easy"));
        question.setKind(CodingPractice.Kind.CODING);
        question.setCodingProblem(problem);
        return question;
    }

    private boolean usesJavaGrounding(Interview interview) {
        return JavaBackendInterview.ROLE.equals(interview.getRole())
                && (interview.getRound() == null || interview.getRound() == InterviewRound.TECHNICAL);
    }

    private InterviewQuestionResponse firstCustomRoleQuestion(Interview interview) {
        try {
            return newQuestion(geminiService.generateCustomRoleQuestion(customRoleContext(interview)));
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Could not generate the first question");
        }
    }

    private InterviewQuestionResponse nextCustomRoleQuestion(Interview interview) throws IOException {
        return newQuestion(geminiService.generateCustomRoleQuestion(customRoleContext(interview)));
    }

    private GeminiService.CustomRoleContext customRoleContext(Interview interview) {
        var answers = interview.getAnswers() == null ? List.<InterviewAnswer>of() : interview.getAnswers();
        var recentTurns = answers.subList(Math.max(0, answers.size() - 2), answers.size()).stream()
                .map(ans -> new GeminiService.TurnContext(
                        bound(ans.getQuestion(), 400),
                        bound(StudentPracticeService.context(ans.getAnswer() == null ? "" : ans.getAnswer()), 800)))
                .toList();
        var asked = interview.getQuestions() == null ? List.<String>of()
                : interview.getQuestions().stream().map(q -> bound(q.getQuestion(), 400)).toList();
        return new GeminiService.CustomRoleContext(
                interview.getRole(),
                interview.getJobDescription(),
                interview.getCustomResumeContext() == null ? List.of() : interview.getCustomResumeContext(),
                recentTurns,
                asked, interview.getRound(), interview.getFocus(), interview.getDifficulty());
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
                        interview.getAnsweredQuestions(), interview.getOverallScore(), interview.getRole(), interview.getRound());
        });
    }

    public InterviewResultsResponse results(User user, String interviewId) {
        Interview interview = expireIfNeeded(load(user, interviewId));
        return new InterviewResultsResponse(interview.getId(), interview.getStatus(), interview.getStartedAt(),
                interview.getCompletedAt(), interview.getAbandonedAt(), interview.getAbandonReason(),
                interview.getTotalQuestions(), interview.getAnsweredQuestions(), interview.getOverallScore(),
                interview.getQuestions(), interview.getAnswers(), interview.getRole(), interview.getJobDescription(),
                summarizePerformance(interview), interview.getRound(),
                interview.getProctoredEvents() == null ? List.of() : interview.getProctoredEvents());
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
                if (currentQuestion(interview).getCodingProblem() == null) evaluate(interview, answer);
                else evaluateCode(interview.getUserId(), currentQuestion(interview).getCodingProblem(), answer);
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
                int index = interview.getCurrentQuestionIndex() + 1;
                var next = isCoding(interview, index) ? codingQuestion(interview, index)
                        : interview.getRole() == null && interview.getRound() == null && interview.getDifficulty() == null
                        ? newQuestion(geminiService.generateNextInterviewQuestion(answer.getQuestion(), answer.getAnswer()))
                        : usesJavaGrounding(interview)
                            ? nextRoleQuestion(interview)
                            : nextCustomRoleQuestion(interview);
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

    private void evaluateCode(String owner, CodingPractice.Problem problem, InterviewAnswer answer) {
        var result = judge.run(owner, problem, answer.getAnswer(), false);
        answer.setCodingResult(result);
        answer.setScore(10.0 * result.passed() / result.total());
        answer.setFeedback("Graded tests passed: " + result.passed() + " of " + result.total());
        answer.setEvaluatedAt(now());
        answer.setStatus(EVALUATED);
    }

    private void evaluate(Interview interview, InterviewAnswer answer) throws IOException {
        var evaluation = interview.getRound() == null
                ? geminiService.evaluateInterviewAnswer(answer.getQuestion(), answer.getAnswer())
                : geminiService.evaluateInterviewAnswer(answer.getQuestion(), answer.getAnswer(), interview.getRound());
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
        question.setKind(CodingPractice.Kind.FUNDAMENTALS);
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
                interview.getAbandonReason(), interview.getRole(), interview.getRound(), interview.isProctored());
    }

    private Instant deadlineInstant(LocalDateTime deadline) {
        // Session arithmetic and MongoDB's LocalDateTime conversion use the server's default zone.
        return deadline == null ? null : deadline.atZone(ZoneId.systemDefault()).toInstant();
    }

    private ResponseStatusException conflict(String reason) {
        return new ResponseStatusException(HttpStatus.CONFLICT, reason);
    }
}
