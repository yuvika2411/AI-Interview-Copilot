package com.aiinterview.copilot.service;

import com.aiinterview.copilot.dto.InterviewAnswerEvaluationResponse;
import com.aiinterview.copilot.dto.InterviewQuestionResponse;
import com.aiinterview.copilot.dto.LiveInterviewResponse;
import com.aiinterview.copilot.entity.Interview;
import com.aiinterview.copilot.entity.InterviewAnswer;
import com.aiinterview.copilot.entity.User;
import com.aiinterview.copilot.repository.InterviewRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class InterviewService {

    private final InterviewRepository interviewRepository;
    private final GeminiService geminiService;

    private static final int QUESTION_TIME_LIMIT_SECONDS = 120;

    private LocalDateTime getQuestionDeadline(Interview interview) {

        if (interview.getQuestionStartedAt() == null) {
            return null;
        }

        return interview.getQuestionStartedAt()
                .plusSeconds(QUESTION_TIME_LIMIT_SECONDS);
    }

    public InterviewService(
            InterviewRepository interviewRepository,
            GeminiService geminiService) {

        this.interviewRepository = interviewRepository;
        this.geminiService = geminiService;
    }

    public Interview startInterview(User user, int totalQuestions) {

        if (totalQuestions <= 0 || totalQuestions > 20) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Total questions must be between 1 and 20"
            );
        }

        Interview interview = new Interview();

        interview.setUserId(user.getId());
        interview.setStartedAt(LocalDateTime.now());
        interview.setTotalQuestions(totalQuestions);
        interview.setAnsweredQuestions(0);
        interview.setOverallScore(0.0);
        interview.setStatus("IN_PROGRESS");

        InterviewQuestionResponse firstQuestion =
                geminiService.generateFirstInterviewQuestion();

        interview.setQuestions(
                new ArrayList<>(List.of(firstQuestion))
        );

        interview.setCurrentQuestionIndex(0);
        interview.setQuestionStartedAt(LocalDateTime.now());

        return interviewRepository.save(interview);
    }

    public InterviewAnswerEvaluationResponse evaluateAndSaveAnswer(
            User user,
            String interviewId,
            String answer) throws IOException {

        Interview interview =
                interviewRepository.findById(interviewId)
                        .orElseThrow(() ->
                                new ResponseStatusException(HttpStatus.NOT_FOUND, "Interview not found")
                        );

        if (!interview.getUserId().equals(user.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not allowed to access this interview");
        }

        if (!"IN_PROGRESS".equals(interview.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Interview is already completed or not active"
            );
        }

        if (interview.getAnsweredQuestions() >= interview.getTotalQuestions()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "All interview questions have already been answered"
            );
        }

        if (answer == null || answer.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Answer cannot be empty"
            );
        }

        List<InterviewQuestionResponse> questions =
                interview.getQuestions();

        int currentIndex = interview.getCurrentQuestionIndex();

        if (questions == null ||
                currentIndex < 0 ||
                currentIndex >= questions.size()) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "No active question available"
            );
        }

        if (interview.getAnsweredQuestions() != currentIndex) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Current question has already been answered"
            );
        }

        InterviewQuestionResponse activeQuestion =
                questions.get(currentIndex);

        String currentQuestion = activeQuestion.getQuestion();

        LocalDateTime deadline = getQuestionDeadline(interview);

        if (deadline == null) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Question timer has not started"
            );
        }

        if (!LocalDateTime.now().isBefore(deadline)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Time is up for this question"
            );
        }

        InterviewAnswerEvaluationResponse evaluation =
                geminiService.evaluateInterviewAnswer(
                        currentQuestion,
                        answer
                );

        InterviewAnswer interviewAnswer = new InterviewAnswer();

        interviewAnswer.setStatus("ANSWERED");
        interviewAnswer.setQuestion(currentQuestion);
        interviewAnswer.setAnswer(answer);
        interviewAnswer.setScore(evaluation.getScore());
        interviewAnswer.setStrengths(evaluation.getStrengths());
        interviewAnswer.setWeaknesses(evaluation.getWeaknesses());
        interviewAnswer.setFeedback(evaluation.getFeedback());
        interviewAnswer.setImprovedAnswer(
                evaluation.getImprovedAnswer()
        );

        if (interview.getAnswers() == null) {
            interview.setAnswers(new ArrayList<>());
        }

        interview.getAnswers().add(interviewAnswer);

        interview.setAnsweredQuestions(
                interview.getAnsweredQuestions() + 1
        );

        if (interview.getAnsweredQuestions() >= interview.getTotalQuestions()) {

            double totalScore = interview.getAnswers()
                    .stream()
                    .mapToInt(InterviewAnswer::getScore)
                    .sum();

            double overallScore =
                    totalScore / interview.getTotalQuestions();

            interview.setOverallScore(overallScore);
            interview.setStatus("COMPLETED");
            interview.setCompletedAt(LocalDateTime.now());
            interview.setQuestionStartedAt(null);

        } else {

            // Generate next question based on previous answer
            InterviewQuestionResponse nextQuestion =
                    geminiService.generateNextInterviewQuestion(
                            currentQuestion,
                            answer
                    );

            // Save newly generated question
            interview.getQuestions().add(nextQuestion);

            // Move to the next question
            interview.setCurrentQuestionIndex(
                    interview.getCurrentQuestionIndex() + 1
            );

            // Start the new question timer
            interview.setQuestionStartedAt(LocalDateTime.now());
        }

        interviewRepository.save(interview);

        return evaluation;
    }

    public LiveInterviewResponse getLiveInterviewResponse(
            User user,
            String interviewId) {

        Interview interview = interviewRepository.findById(interviewId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Interview not found"
                ));

        if (!interview.getUserId().equals(user.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Access denied"
            );
        }

        InterviewQuestionResponse nextQuestion = null;

        if ("IN_PROGRESS".equals(interview.getStatus())) {

            int index = interview.getCurrentQuestionIndex();

            if (interview.getQuestions() != null
                    && index >= 0
                    && index < interview.getQuestions().size()) {

                nextQuestion = interview.getQuestions().get(index);
            }
        }

        return new LiveInterviewResponse(
                interview.getId(),
                interview.getStatus(),
                interview.getAnsweredQuestions(),
                interview.getTotalQuestions(),
                nextQuestion,
                "IN_PROGRESS".equals(interview.getStatus())
                        ? getQuestionDeadline(interview)
                        : null
        );
    }


}