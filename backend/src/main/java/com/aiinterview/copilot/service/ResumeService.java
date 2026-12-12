package com.aiinterview.copilot.service;

import com.aiinterview.copilot.dto.InterviewQuestionResponse;
import com.aiinterview.copilot.dto.ResumeAnalysisResponse;
import com.aiinterview.copilot.dto.ResumeFeedbackResponse;
import com.aiinterview.copilot.dto.ResumeUploadResponse;
import com.aiinterview.copilot.entity.ResumeAnalysis;
import com.aiinterview.copilot.entity.User;
import com.aiinterview.copilot.repository.ResumeAnalysisRepository;
import com.aiinterview.copilot.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import java.util.Map;

@Service
public class ResumeService {

    private final CloudinaryService cloudinaryService;
    private final UserRepository userRepository;
    private final ResumeParserService resumeParserService;
    private final GeminiService geminiService;
    private final ResumeAnalysisRepository resumeAnalysisRepository;

    public ResumeService(
            CloudinaryService cloudinaryService,
            UserRepository userRepository,
            ResumeParserService resumeParserService,
            GeminiService geminiService,
            ResumeAnalysisRepository resumeAnalysisRepository) {

        this.cloudinaryService = cloudinaryService;
        this.userRepository = userRepository;
        this.resumeParserService = resumeParserService;
        this.geminiService = geminiService;
        this.resumeAnalysisRepository= resumeAnalysisRepository;
    }

    public ResumeUploadResponse uploadResume(
            User user,
            MultipartFile file
    ) throws IOException {

        resumeParserService.validatePdf(file);

        Map<String, Object> uploadResult =
                cloudinaryService.uploadResume(
                        file,
                        user.getId()
                );

        String resumeUrl =
                (String) uploadResult.get("secure_url");

        String resumePublicId =
                (String) uploadResult.get("public_id");

        if (resumeUrl == null || resumeUrl.isBlank()) {
            throw new IllegalStateException(
                    "Resume upload failed"
            );
        }

        user.setResumeUrl(resumeUrl);
        user.setResumePublicId(resumePublicId);
        userRepository.save(user);

        return new ResumeUploadResponse(
                resumeUrl,
                "Resume uploaded successfully"
        );
    }

    public void deleteResume(User user) throws IOException {

        if (user.getResumePublicId() != null) {
            cloudinaryService.deleteResume(user.getResumePublicId());
            user.setResumeUrl(null);
            user.setResumePublicId(null);
            userRepository.save(user);
        }
        resumeAnalysisRepository.deleteByUserId(user.getId());
    }

    public ResumeAnalysisResponse analyzeResume( User user, MultipartFile file) throws IOException {
        String resumeText = resumeParserService.extractText(file);
        if (resumeText.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Resume has no extractable text");
        }
        ResumeAnalysisResponse analysis = geminiService.analyzeResume(resumeText);

        ResumeAnalysis resumeAnalysis = resumeAnalysisRepository
                        .findByUserId(user.getId())
                        .orElseGet(ResumeAnalysis::new);

        resumeAnalysis.setUserId(user.getId());

        resumeAnalysis.setName(analysis.getName());
        resumeAnalysis.setEmail(analysis.getEmail());
        resumeAnalysis.setSkills(analysis.getSkills());
        resumeAnalysis.setEducation(analysis.getEducation());
        resumeAnalysis.setExperience(analysis.getExperience());
        resumeAnalysis.setProjects(analysis.getProjects());
        resumeAnalysis.setCertifications(analysis.getCertifications());
        resumeAnalysis.setAchievements(analysis.getAchievements());

        resumeAnalysisRepository.save(resumeAnalysis);

        return analysis;
    }

    public ResumeAnalysisResponse getResumeAnalysis(User user){
        ResumeAnalysis resumeAnalysis= resumeAnalysisRepository
                .findByUserId(user.getId())
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND, "Resume analysis not found")
                );

        return convertToResponse(resumeAnalysis);
    }

    private ResumeAnalysisResponse convertToResponse(
            ResumeAnalysis analysis) {

        return new ResumeAnalysisResponse(
                analysis.getName(),
                analysis.getEmail(),
                analysis.getSkills(),
                analysis.getEducation(),
                analysis.getExperience(),
                analysis.getProjects(),
                analysis.getCertifications(),
                analysis.getAchievements()
        );
    }

    public ResumeFeedbackResponse generateResumeFeedback(User user)
            throws IOException {

        ResumeAnalysis analysis =
                resumeAnalysisRepository
                        .findByUserId(user.getId())
                        .orElseThrow(() ->
                                new ResponseStatusException(HttpStatus.NOT_FOUND, "Resume analysis not found")
                        );

        return geminiService.generateResumeFeedback(analysis);
    }

    public List<InterviewQuestionResponse> generateInterviewQuestions(
            User user) throws IOException {

        ResumeAnalysis analysis =
                resumeAnalysisRepository
                        .findByUserId(user.getId())
                        .orElseThrow(() ->
                                new ResponseStatusException(HttpStatus.NOT_FOUND, "Resume analysis not found")
                        );

        return geminiService.generateInterviewQuestions(analysis);
    }

}