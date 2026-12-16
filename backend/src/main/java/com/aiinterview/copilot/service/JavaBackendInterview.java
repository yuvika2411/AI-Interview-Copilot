package com.aiinterview.copilot.service;

import com.aiinterview.copilot.dto.InterviewQuestionResponse;
import com.aiinterview.copilot.entity.Interview;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Selects the topic and projects candidate text onto a role-specific technical vocabulary. */
final class JavaBackendInterview {

    static final String ROLE = "JAVA_BACKEND_DEVELOPER";
    static final String DISPLAY_NAME = "Java Backend Developer";
    private static final int MAX_QUESTION_CONTEXT = 400;

    private JavaBackendInterview() {
    }

    static boolean isJavaPreset(String role) {
        return ROLE.equalsIgnoreCase(role) || DISPLAY_NAME.equalsIgnoreCase(role);
    }

    static List<String> relevantSkills(List<String> resumeSkills) {
        return resumeSkills == null ? List.of() : signals(String.join(" ", resumeSkills));
    }

    static QuestionContext context(Interview interview) {
        var questions = interview.getQuestions();
        var current = questions.isEmpty() ? null : questions.getLast();
        var answers = interview.getAnswers();
        List<String> latest = answers.isEmpty() ? List.of() : signals(answers.getLast().getAnswer());
        List<String> resumeSkills = interview.getRoleResumeSkills();
        List<String> jobRequirements = signals(interview.getJobDescription());

        // The current answer already has a saved evaluation when this method is used for a next question.
        List<Turn> recentTurns = answers.subList(Math.max(0, answers.size() - 2), answers.size()).stream()
                .map(answer -> new Turn(questionContext(answer.getQuestion()), signals(answer.getAnswer())))
                .toList();
        Topic currentTopic = current == null ? null : Topic.valueOf(current.getTopic());
        boolean followUp = current != null && !Boolean.TRUE.equals(current.getFollowUp())
                && currentTopic.matchesAny(latest);
        Topic nextTopic = followUp ? currentTopic : Arrays.stream(Topic.values())
                .filter(topic -> topic != currentTopic)
                .min(Comparator.<Topic>comparingLong(topic -> questions.stream()
                                .filter(question -> topic.name().equals(question.getTopic())).count())
                        .thenComparingInt(topic -> -topic.priority(jobRequirements, resumeSkills, latest)))
                .orElseThrow();

        return new QuestionContext("Java Backend Developer", nextTopic.name(), followUp, resumeSkills,
                jobRequirements, recentTurns,
                questions.stream().map(InterviewQuestionResponse::getQuestion)
                        .map(JavaBackendInterview::questionContext).toList(), interview.getDifficulty());
    }

    static boolean isTopic(String name) {
        return Arrays.stream(Topic.values()).anyMatch(topic -> topic.name().equals(name));
    }

    static List<String> searchTerms(QuestionContext context) {
        Topic topic = Topic.valueOf(context.topic());
        List<String> latest = context.recentTurns().isEmpty() ? List.of() : context.recentTurns().getLast().answerConcepts();
        return Stream.of(latest, context.jobRequirements(), context.resumeSkills()).flatMap(List::stream)
                .filter(signal -> topic.terms.stream().anyMatch(term -> term.label().equals(signal)))
                .distinct().limit(12).toList();
    }

    private static List<String> signals(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        return Arrays.stream(Topic.values()).flatMap(topic -> topic.terms.stream())
                .filter(term -> term.pattern().matcher(text).find()).map(Term::label).distinct().toList();
    }

    private static String questionContext(String question) {
        return question.substring(0, Math.min(question.length(), MAX_QUESTION_CONTEXT));
    }

    private enum Topic {
        JAVA("Java", "collections", "HashMap", "generics", "streams", "concurrency", "threads", "JVM", "exceptions",
                "immutability", "synchronization", "CompletableFuture", "garbage collection"),
        SPRING("Spring", "Spring Boot", "dependency injection", "Spring MVC", "Spring Security", "Spring Data",
                "beans", "configuration", "profiles", "transaction propagation", "Actuator"),
        PERSISTENCE("SQL", "MongoDB", "PostgreSQL", "MySQL", "JPA", "Hibernate", "index", "indexes", "transactions",
                "schema", "query", "aggregation", "optimistic locking", "query plan", "isolation", "N+1"),
        API("REST", "HTTP", "OpenAPI", "validation", "idempotency", "JWT", "OAuth", "authentication", "pagination",
                "status codes", "rate limiting", "error handling", "authorization"),
        TESTING_AND_OPERATIONS("JUnit", "Mockito", "integration tests", "unit tests", "Testcontainers", "Docker",
                "Maven", "Redis", "logging", "metrics", "CI", "Kubernetes", "observability", "caching");

        private final List<Term> terms;

        Topic(String... terms) {
            this.terms = Arrays.stream(terms).map(Term::new).toList();
        }

        boolean matchesAny(List<String> signals) {
            return terms.stream().anyMatch(term -> signals.contains(term.label()));
        }

        int priority(List<String> jobRequirements, List<String> resumeSkills, List<String> latest) {
            return (matchesAny(jobRequirements) ? 4 : 0) + (matchesAny(resumeSkills) ? 2 : 0)
                    + (matchesAny(latest) ? 1 : 0);
        }
    }

    private record Term(String label, Pattern pattern) {
        Term(String label) {
            this(label, Pattern.compile("(?<![\\p{L}\\p{N}])" + Pattern.quote(label) + "(?![\\p{L}\\p{N}])",
                    Pattern.CASE_INSENSITIVE));
        }
    }

    record Turn(String question, List<String> answerConcepts) {
    }

    record QuestionContext(String role, String topic, boolean followUp, List<String> resumeSkills,
                           List<String> jobRequirements, List<Turn> recentTurns, List<String> askedQuestions,
                           com.aiinterview.copilot.dto.InterviewDifficulty difficulty) {
        QuestionContext(String role, String topic, boolean followUp, List<String> resumeSkills,
                        List<String> jobRequirements, List<Turn> recentTurns, List<String> askedQuestions) {
            this(role, topic, followUp, resumeSkills, jobRequirements, recentTurns, askedQuestions, null);
        }
    }
}
