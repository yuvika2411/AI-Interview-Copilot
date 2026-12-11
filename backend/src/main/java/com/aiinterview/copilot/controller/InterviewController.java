package com.aiinterview.copilot.controller;

import com.aiinterview.copilot.dto.LiveInterviewResponse;
import com.aiinterview.copilot.entity.Interview;
import com.aiinterview.copilot.entity.User;
import com.aiinterview.copilot.service.InterviewService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users/interview")
public class InterviewController {

    private final InterviewService interviewService;

    public InterviewController(InterviewService interviewService) {
        this.interviewService = interviewService;
    }

    @PostMapping("/start")
    public ResponseEntity<LiveInterviewResponse> startInterview(
            @AuthenticationPrincipal User user,
            @RequestParam int totalQuestions) {

        Interview interview =
                interviewService.startInterview(user, totalQuestions);

        LiveInterviewResponse response =
                interviewService.getLiveInterviewResponse(
                        user,
                        interview.getId()
                );

        return ResponseEntity.ok(response);
    }

    @GetMapping("/{interviewId}/live")
    public ResponseEntity<LiveInterviewResponse> getLiveInterview(
            @AuthenticationPrincipal User user,
            @PathVariable String interviewId) {

        LiveInterviewResponse response =
                interviewService.getLiveInterviewResponse(
                        user,
                        interviewId
                );

        return ResponseEntity.ok(response);
    }
}
