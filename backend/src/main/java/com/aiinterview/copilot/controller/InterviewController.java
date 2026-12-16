package com.aiinterview.copilot.controller;

import com.aiinterview.copilot.dto.InterviewRound;
import com.aiinterview.copilot.dto.ProctoredEvent;
import com.aiinterview.copilot.dto.CodingPractice;
import com.aiinterview.copilot.dto.InterviewAnswerRequest;
import com.aiinterview.copilot.dto.InterviewHistoryEntry;
import com.aiinterview.copilot.dto.InterviewResultsResponse;
import com.aiinterview.copilot.dto.LiveInterviewResponse;
import com.aiinterview.copilot.entity.User;
import com.aiinterview.copilot.service.InterviewService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users/interview")
public class InterviewController {

    private final InterviewService interviewService;

    public InterviewController(InterviewService interviewService) {
        this.interviewService = interviewService;
    }

    @PostMapping("/start")
    public LiveInterviewResponse startInterview(@AuthenticationPrincipal User user, @RequestParam int totalQuestions,
                                                @Valid @RequestBody(required = false) StartContext context) {
        if (context != null && context.difficulty() != null) {
            return interviewService.startInterview(user, totalQuestions, context.role(), context.jobDescription(),
                    context.round(), !Boolean.FALSE.equals(context.useResume()), context.technicalMode(),
                    context.proctored(), context.focus(), context.difficulty());
        }
        if (context != null && (context.round() != null || context.useResume() != null || context.technicalMode() != null || context.proctored())) {
            return interviewService.startInterview(user, totalQuestions, context.role(), context.jobDescription(),
                    context.round(), !Boolean.FALSE.equals(context.useResume()), context.technicalMode(), context.proctored(), context.focus());
        }
        return interviewService.startInterview(user, totalQuestions,
                context == null ? null : context.role(), context == null ? null : context.jobDescription());
    }

    @GetMapping("/capabilities")
    public Capabilities capabilities() { return new Capabilities(interviewService.codingAvailable()); }

    @PostMapping("/{interviewId}/questions/{questionId}/samples")
    public CodingPractice.Result samples(@AuthenticationPrincipal User user, @PathVariable String interviewId,
                                         @PathVariable String questionId, @Valid @RequestBody SampleCode code) {
        return interviewService.runSamples(user, interviewId, questionId, code.code());
    }

    public record Capabilities(boolean codingAvailable) {}
    public record SampleCode(@jakarta.validation.constraints.NotBlank @Size(max = 8000) String code) {}

    @PostMapping("/{interviewId}/events")
    public void recordProctoredEvent(@AuthenticationPrincipal User user, @PathVariable String interviewId,
                                    @Valid @RequestBody ProctoredEvent event) {
        interviewService.recordProctoredEvent(user, interviewId, event);
    }

    @GetMapping("/{interviewId}/live")
    public LiveInterviewResponse getLiveInterview(@AuthenticationPrincipal User user, @PathVariable String interviewId) {
        return interviewService.getLiveInterviewResponse(user, interviewId);
    }

    @PostMapping("/evaluate")
    public LiveInterviewResponse evaluateInterviewAnswer(@AuthenticationPrincipal User user,
                                                         @Valid @RequestBody InterviewAnswerRequest request) {
        return interviewService.submitAnswer(user, request);
    }

    @PostMapping("/{interviewId}/questions/{questionId}/retry")
    public LiveInterviewResponse retryAnswer(@AuthenticationPrincipal User user, @PathVariable String interviewId,
                                             @PathVariable String questionId) {
        return interviewService.retry(user, interviewId, questionId);
    }

    @PostMapping("/{interviewId}/abandon")
    public LiveInterviewResponse abandon(@AuthenticationPrincipal User user, @PathVariable String interviewId) {
        return interviewService.abandon(user, interviewId);
    }

    @GetMapping("/history")
    public HistoryResponse history(@AuthenticationPrincipal User user, @RequestParam(defaultValue = "0") int page,
                                   @RequestParam(defaultValue = "20") int size) {
        var history = interviewService.history(user, page, size);
        return new HistoryResponse(history.getContent(), page, size, history.hasNext());
    }

    @GetMapping("/{interviewId}/results")
    public InterviewResultsResponse results(@AuthenticationPrincipal User user, @PathVariable String interviewId) {
        var result = interviewService.results(user, interviewId);
        if ("IN_PROGRESS".equals(result.status())) {
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT,
                    "Finish the interview to see results");
        }
        return result;
    }

    public record StartContext(@Size(max = 120) String role,
                               @Size(max = 4000) String jobDescription, InterviewRound round, Boolean useResume, CodingPractice.Mode technicalMode, boolean proctored, @Size(max = 500) String focus, com.aiinterview.copilot.dto.InterviewDifficulty difficulty) {
    }

    public record HistoryResponse(List<InterviewHistoryEntry> interviews, int page, int size, boolean hasNext) {
    }
}
