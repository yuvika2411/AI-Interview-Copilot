package com.aiinterview.copilot.controller;

import com.aiinterview.copilot.dto.InterviewAnswerRequest;
import com.aiinterview.copilot.dto.InterviewHistoryEntry;
import com.aiinterview.copilot.dto.InterviewResultsResponse;
import com.aiinterview.copilot.dto.LiveInterviewResponse;
import com.aiinterview.copilot.entity.User;
import com.aiinterview.copilot.service.InterviewService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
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
        return interviewService.startInterview(user, totalQuestions,
                context == null ? null : context.role(), context == null ? null : context.jobDescription());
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
        return interviewService.results(user, interviewId);
    }

    public record StartContext(@Pattern(regexp = "JAVA_BACKEND_DEVELOPER") String role,
                               @Size(max = 4000) String jobDescription) {
    }

    public record HistoryResponse(List<InterviewHistoryEntry> interviews, int page, int size, boolean hasNext) {
    }
}
