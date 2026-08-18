package com.aiinterview.copilot.controller;

import com.aiinterview.copilot.dto.ResumeAnalysisResponse;
import com.aiinterview.copilot.dto.ResumeFeedbackResponse;
import com.aiinterview.copilot.dto.ResumeUploadResponse;
import com.aiinterview.copilot.entity.User;
import com.aiinterview.copilot.service.GeminiService;
import com.aiinterview.copilot.service.ResumeParserService;
import com.aiinterview.copilot.service.ResumeService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import com.aiinterview.copilot.dto.InterviewQuestionResponse;
import com.aiinterview.copilot.dto.InterviewAnswerRequest;
import com.aiinterview.copilot.dto.InterviewAnswerEvaluationResponse;
import java.util.List;

@RestController
@RequestMapping("/api/users")
public class ResumeController {

    private final ResumeService resumeService;
    private final ResumeParserService resumeParserService;
    private final GeminiService geminiService;

    public ResumeController(
            ResumeService resumeService,
            ResumeParserService resumeParserService,
            GeminiService geminiService) {
        this.resumeService = resumeService;
        this.resumeParserService=  resumeParserService;
        this.geminiService= geminiService;
    }

    @PostMapping("/resume")
    public ResponseEntity<ResumeUploadResponse> uploadResume(
            @RequestParam("file") MultipartFile file) throws  IOException{

        Authentication authentication =
                SecurityContextHolder
                        .getContext()
                        .getAuthentication();

        User user = (User) authentication.getPrincipal();

        ResumeUploadResponse response =
                resumeService.uploadResume(user, file);

        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/resume")
    public ResponseEntity<String> deleteResume() throws IOException{
        Authentication authentication =
                SecurityContextHolder
                        .getContext()
                        .getAuthentication();

        User user = (User) authentication.getPrincipal();
        resumeService.deleteResume(user);
        return ResponseEntity.ok("Resume deleted Successfully");
    }

    @PostMapping("/resume/parse")
    public ResponseEntity<String> parse(@RequestParam("file") MultipartFile file) throws IOException{
        String content= resumeParserService.extractText(file);
        return ResponseEntity.ok(content);
    }

    @PostMapping("/resume/analyze")
    public ResponseEntity<ResumeAnalysisResponse> analyzeResume(@RequestParam("file") MultipartFile file) throws IOException {
        Authentication authentication =
                SecurityContextHolder
                        .getContext()
                        .getAuthentication();

        User user = (User) authentication.getPrincipal();

        ResumeAnalysisResponse analysis =
                resumeService.analyzeResume(user, file);

        return ResponseEntity.ok(analysis);
    }
    @GetMapping("/gemini-test")
    public ResponseEntity<String> testGemini() {
        return ResponseEntity.ok(
                geminiService.testGemini()
        );
    }

    @GetMapping("/resume/analysis")
    public ResponseEntity<ResumeAnalysisResponse> getResumeAnalysis(){
        Authentication authentication =
                SecurityContextHolder
                        .getContext()
                        .getAuthentication();

        User user = (User) authentication.getPrincipal();

        ResumeAnalysisResponse analysis =
                resumeService.getResumeAnalysis(user);

        return ResponseEntity.ok(analysis);
    }

    @GetMapping("/resume/feedback")
    public ResponseEntity<ResumeFeedbackResponse> getResumeFeedback()
            throws IOException {

        Authentication authentication =
                SecurityContextHolder
                        .getContext()
                        .getAuthentication();

        User user = (User) authentication.getPrincipal();

        ResumeFeedbackResponse feedback =
                resumeService.generateResumeFeedback(user);

        return ResponseEntity.ok(feedback);
    }

    @GetMapping("/interview/questions")
    public ResponseEntity<List<InterviewQuestionResponse>>
    generateInterviewQuestions() throws IOException {

        Authentication authentication =
                SecurityContextHolder
                        .getContext()
                        .getAuthentication();

        User user =
                (User) authentication.getPrincipal();

        List<InterviewQuestionResponse> questions =
                resumeService.generateInterviewQuestions(user);

        return ResponseEntity.ok(questions);
    }

    @PostMapping("/interview/evaluate")
    public ResponseEntity<InterviewAnswerEvaluationResponse>
    evaluateInterviewAnswer(
            @RequestBody InterviewAnswerRequest request)
            throws IOException {

        InterviewAnswerEvaluationResponse evaluation =
                geminiService.evaluateInterviewAnswer(
                        request.getQuestion(),
                        request.getAnswer()
                );

        return ResponseEntity.ok(evaluation);
    }

}


