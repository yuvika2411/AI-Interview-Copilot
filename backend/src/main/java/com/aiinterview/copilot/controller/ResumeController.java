package com.aiinterview.copilot.controller;

import com.aiinterview.copilot.dto.*;
import com.aiinterview.copilot.entity.User;
import com.aiinterview.copilot.service.ResumeParserService;
import com.aiinterview.copilot.service.ResumeService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import jakarta.validation.Valid;
import java.util.List;

@RestController
@RequestMapping("/api/users")
public class ResumeController {

    private final ResumeService resumeService;
    private final ResumeParserService resumeParserService;

    public ResumeController(
            ResumeService resumeService,
            ResumeParserService resumeParserService) {
        this.resumeService = resumeService;
        this.resumeParserService=  resumeParserService;
    }

    @PostMapping("/resume")
    public ResponseEntity<ResumeUploadResponse> uploadResume(
            @AuthenticationPrincipal User user,
            @RequestParam("file") MultipartFile file) throws IOException {

        ResumeUploadResponse response =
                resumeService.uploadResume(user, file);

        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/resume")
    public ResponseEntity<String> deleteResume(@AuthenticationPrincipal User user) throws IOException {

        resumeService.deleteResume(user);
        return ResponseEntity.ok("Resume deleted Successfully");
    }

    @PostMapping("/resume/parse")
    public ResponseEntity<String> parse(@RequestParam("file") MultipartFile file) throws IOException {
        String content= resumeParserService.extractText(file);
        return ResponseEntity.ok(content);
    }

    @PostMapping("/resume/analyze")
    public ResponseEntity<ResumeAnalysisResponse> analyzeResume(
            @AuthenticationPrincipal User user,
            @RequestParam("file") MultipartFile file) throws IOException {

        ResumeAnalysisResponse analysis =
                resumeService.analyzeResume(user, file);

        return ResponseEntity.ok(analysis);
    }

    @GetMapping("/resume/analysis")
    public ResponseEntity<ResumeAnalysisResponse> getResumeAnalysis(@AuthenticationPrincipal User user){

        ResumeAnalysisResponse analysis =
                resumeService.getResumeAnalysis(user);

        return ResponseEntity.ok(analysis);
    }

    @GetMapping("/resume/profile")
    public ResumeProfile resumeProfile(@AuthenticationPrincipal User user) {
        return resumeService.getProfile(user);
    }

    @PutMapping("/resume/profile")
    public ResumeProfile confirmResumeProfile(@AuthenticationPrincipal User user,
                                              @Valid @RequestBody ResumeProfile.Confirmation confirmation) {
        return resumeService.confirmProfile(user, confirmation);
    }

    @GetMapping("/resume/feedback")
    public ResponseEntity<ResumeFeedbackResponse> getResumeFeedback(@AuthenticationPrincipal User user)
            throws IOException {

        ResumeFeedbackResponse feedback =
                resumeService.generateResumeFeedback(user);

        return ResponseEntity.ok(feedback);
    }

    @GetMapping("/interview/questions")
    public ResponseEntity<List<InterviewQuestionResponse>>
    generateInterviewQuestions(@AuthenticationPrincipal User user) throws IOException {

        List<InterviewQuestionResponse> questions =
                resumeService.generateInterviewQuestions(user);

        return ResponseEntity.ok(questions);
    }

}
