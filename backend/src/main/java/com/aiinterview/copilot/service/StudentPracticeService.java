package com.aiinterview.copilot.service;

import com.aiinterview.copilot.dto.InterviewRubricScores;
import com.aiinterview.copilot.dto.PracticeDtos.*;
import com.aiinterview.copilot.entity.AnswerReplay;
import com.aiinterview.copilot.entity.ResumeAnalysis;
import com.aiinterview.copilot.entity.ResumeDrill;
import com.aiinterview.copilot.entity.User;
import com.aiinterview.copilot.repository.ResumeAnalysisRepository;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.stream.Stream;

@Service
public class StudentPracticeService {
    private final MongoTemplate mongo;
    private final ResumeAnalysisRepository resumes;
    private final GeminiService gemini;
    private final InterviewService interviews;

    public StudentPracticeService(MongoTemplate mongo, ResumeAnalysisRepository resumes,
                                  GeminiService gemini, InterviewService interviews) {
        this.mongo = mongo;
        this.resumes = resumes;
        this.gemini = gemini;
        this.interviews = interviews;
    }

    public DrillView start(User user, BulletSelection selection) throws IOException {
        String bullet = selectedBullet(user, selection);
        var drill = new ResumeDrill();
        drill.setUserId(user.getId());
        drill.setBullet(bullet);
        drill.setQuestion(gemini.defendResume(bullet, "").getQuestion());
        drill.setCreatedAt(Instant.now());
        return view(mongo.insert(drill));
    }

    public BulletReview improve(User user, BulletSelection selection) throws IOException {
        var bullet = selectedBullet(user, selection);
        return new BulletReview(bullet, gemini.improveResumeBullet(bullet));
    }

    private String selectedBullet(User user, BulletSelection selection) {
        var resume = analysis(user);
        List<String> bullets = switch (selection.section()) {
            case PROJECT -> at(resume.getProjects(), selection.item()).getDescription();
            case EXPERIENCE -> at(resume.getExperience(), selection.item()).getDescription();
        };
        String bullet = at(bullets, selection.bullet());
        if (bullet.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a resume bullet with text");
        return bullet;
    }

    public DrillView answer(User user, String id, int turn, Answer answer) throws IOException {
        var drill = owned(user, id, ResumeDrill.class);
        if (turn != drill.getAnswers().size() || turn < 0 || turn > 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Open the current drill turn");
        }
        String question = turn == 0 ? drill.getQuestion() : drill.getFollowUp();
        var assessed = evaluate(question, answer.answer());
        if (turn == 0) drill.setFollowUp(gemini.defendResume(drill.getBullet(), answer.answer()).getQuestion());
        drill.getAnswers().add(assessed);
        try {
            return view(mongo.save(drill));
        } catch (OptimisticLockingFailureException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Drill already advanced; reload it");
        }
    }

    public ReplayView replay(User user, ReplayRequest request) throws IOException {
        if (request.source() != Source.INTERVIEW) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Improve answers from completed interview analysis");
        }
        var results = interviews.results(user, request.sourceId());
        if (!"COMPLETED".equals(results.status())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Complete the interview before improving an answer");
        }
        var stored = results.answers().stream()
                .filter(answer -> request.questionId() != null && request.questionId().equals(answer.getQuestionId()))
                .findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Saved answer not found"));
        String question = stored.getQuestion();
        var before = new Assessment(stored.getAnswer(), stored.getRubricVersion(), stored.getRubricScores(),
                stored.getScore(), stored.getFeedback(), stored.getSubmittedAt() == null ? null :
                stored.getSubmittedAt().atZone(ZoneId.systemDefault()).toInstant());

        if (!InterviewRubricScores.VERSION.equals(before.rubricVersion()) || before.rubricScores() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The saved answer uses an unavailable rubric");
        }
        var after = evaluate(question, request.answer());
        var comparison = gemini.compareReplay(question, before.answer(), after.answer());
        if (!before.answer().contains(comparison.beforeExcerpt()) || !after.answer().contains(comparison.afterExcerpt())
                || !after.answer().contains(comparison.gapExcerpt())) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Comparison did not cite the submitted answers");
        }
        return view(mongo.insert(new AnswerReplay(null, user.getId(), request.source(), request.sourceId(),
                request.questionId(), question, before, after, comparison, Instant.now())));
    }

    public List<Match> compare(User user, JobDescription job) throws IOException {
        var saved = analysis(user);
        var facts = Stream.of(safe(saved.getSkills()).stream(),
                        safe(saved.getProjects()).stream().flatMap(p -> safe(p.getDescription()).stream()),
                        safe(saved.getExperience()).stream().flatMap(e -> safe(e.getDescription()).stream()))
                .flatMap(stream -> stream).filter(text -> !text.isBlank()).map(StudentPracticeService::context)
                .limit(45).toList();
        return gemini.compareJob(job.description(), facts).stream().map(match -> {
            String evidence = match.evidence().strip();
            boolean supported = !evidence.isEmpty() && facts.stream().anyMatch(fact -> fact.contains(evidence));
            return supported && !match.support().equals("MISSING") ? match
                    : new Match(match.requirement(), "MISSING", "", match.suggestion());
        }).toList();
    }

    public List<DrillView> drills(User user) {
        return mongo.find(recent(user), ResumeDrill.class).stream().map(this::view).toList();
    }

    public List<ReplayView> replays(User user) {
        return mongo.find(recent(user), AnswerReplay.class).stream().map(this::view).toList();
    }

    public DrillView drill(User user, String id) { return view(owned(user, id, ResumeDrill.class)); }

    public ReplayView replay(User user, String id) { return view(owned(user, id, AnswerReplay.class)); }

    public void delete(User user) {
        var query = Query.query(Criteria.where("userId").is(user.getId()));
        mongo.remove(query, ResumeDrill.class);
        mongo.remove(query, AnswerReplay.class);
    }

    static String context(String text) {
        return text.replaceAll("(?i)[\\w.+-]+@[\\w.-]+\\.[a-z]{2,}", "[email]")
                .replaceAll("(?<!\\w)\\+?\\d[\\d ().-]{7,}\\d(?!\\w)", "[phone]");
    }

    private Assessment evaluate(String question, String answer) throws IOException {
        var result = gemini.evaluateInterviewAnswer(question, answer);
        var rubric = result.getRubricScores();
        return new Assessment(answer, InterviewRubricScores.VERSION, rubric, rubric.average(), result.getFeedback(), Instant.now());
    }

    private ResumeAnalysis analysis(User user) {
        return resumes.findByUserId(user.getId()).filter(saved -> saved.isFor(user))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Analyze a resume first"));
    }

    private <T> T at(List<T> items, int index) {
        if (items == null || index < 0 || index >= items.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Resume bullet is no longer available");
        }
        return items.get(index);
    }

    private static <T> List<T> safe(List<T> items) { return items == null ? List.of() : items; }

    private Query recent(User user) {
        return Query.query(Criteria.where("userId").is(user.getId()))
                .with(Sort.by(Sort.Direction.DESC, "createdAt")).limit(30);
    }

    private <T> T owned(User user, String id, Class<T> type) {
        var item = mongo.findOne(Query.query(Criteria.where("id").is(id).and("userId").is(user.getId())), type);
        if (item == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Saved practice item not found");
        return item;
    }

    private DrillView view(ResumeDrill drill) {
        return new DrillView(drill.getId(), drill.getBullet(), drill.getQuestion(), drill.getAnswers(),
                drill.getFollowUp(), drill.getCreatedAt());
    }

    private ReplayView view(AnswerReplay replay) {
        return new ReplayView(replay.id(), replay.question(), replay.before(), replay.after(), replay.comparison(), replay.createdAt());
    }
}
