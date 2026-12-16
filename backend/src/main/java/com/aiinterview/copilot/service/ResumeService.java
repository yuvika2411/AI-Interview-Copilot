package com.aiinterview.copilot.service;

import com.aiinterview.copilot.dto.InterviewQuestionResponse;
import com.aiinterview.copilot.dto.ResumeAnalysisResponse;
import com.aiinterview.copilot.dto.ResumeProfile;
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

        String source = fingerprint(file);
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
        user.setResumeFingerprint(source);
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
            user.setResumeFingerprint(null);
            user.setResumePublicId(null);
            userRepository.save(user);
        }
        resumeAnalysisRepository.deleteByUserId(user.getId());
    }

    public ResumeAnalysisResponse analyzeResume( User user, MultipartFile file) throws IOException {
        String source = user.getResumeFingerprint();
        if (source != null && !source.equals(fingerprint(file))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Select the currently uploaded PDF before analyzing");
        }
        String resumeText = resumeParserService.extractText(file);
        if (resumeText.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Resume has no extractable text");
        }
        ResumeAnalysisResponse analysis = geminiService.analyzeResume(resumeText);

        ResumeAnalysis resumeAnalysis = resumeAnalysisRepository
                        .findByUserId(user.getId())
                        .orElseGet(ResumeAnalysis::new);

        var currentUser = userRepository.findById(user.getId()).orElse(user);
        if (!java.util.Objects.equals(source, currentUser.getResumeFingerprint())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A newer resume was uploaded");
        }
        if (!resumeAnalysis.isFor(user)) {
            resumeAnalysis.setConfirmedProfile(null);
            resumeAnalysis.setTargetRole(null);
        }
        resumeAnalysis.setSourceFingerprint(source);
        resumeAnalysis.setUserId(user.getId());

        resumeAnalysis.setName(analysis.getName());
        resumeAnalysis.setEmail(analysis.getEmail());
        resumeAnalysis.setSkills(analysis.getSkills());
        resumeAnalysis.setEducation(analysis.getEducation());
        resumeAnalysis.setExperience(analysis.getExperience());
        resumeAnalysis.setProjects(analysis.getProjects());
        resumeAnalysis.setCertifications(analysis.getCertifications());
        resumeAnalysis.setAchievements(analysis.getAchievements());
        resumeAnalysis.setProfessionalLinks(analysis.getProfessionalLinks());

        resumeAnalysisRepository.save(resumeAnalysis);

        return analysis;
    }

    public ResumeAnalysisResponse getResumeAnalysis(User user){
        ResumeAnalysis resumeAnalysis= resumeAnalysisRepository
                .findByUserId(user.getId())
                .filter(saved -> saved.isFor(user))
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND, "Resume analysis not found")
                );

        return convertToResponse(resumeAnalysis);
    }

    public ResumeProfile getProfile(User user) {
        var saved = resumeAnalysisRepository.findByUserId(user.getId()).filter(analysis -> analysis.isFor(user))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Analyze your current resume first"));
        return new ResumeProfile(saved.getSourceFingerprint(), convertToResponse(saved), saved.getConfirmedProfile(), saved.getTargetRole());
    }

    public ResumeProfile confirmProfile(User user, ResumeProfile.Confirmation confirmation) {
        if (!java.util.Objects.equals(user.getResumeFingerprint(), confirmation.sourceFingerprint())
                || resumeAnalysisRepository.updateConfirmedProfile(user.getId(), confirmation.sourceFingerprint(),
                        confirmation.profile(), confirmation.targetRole()) == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Review the latest resume analysis before confirming");
        }
        return getProfile(user);
    }

    private static String fingerprint(MultipartFile file) throws IOException {
        try (var input = file.getInputStream()) {
            var digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) digest.update(buffer, 0, count);
            return java.util.HexFormat.of().formatHex(digest.digest());
        } catch (java.security.NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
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
                analysis.getAchievements(),
                analysis.getProfessionalLinks() == null ? List.of() : analysis.getProfessionalLinks()
        );
    }

    public ResumeFeedbackResponse generateResumeFeedback(User user)
            throws IOException {

        ResumeAnalysis analysis =
                resumeAnalysisRepository
                        .findByUserId(user.getId())
                        .filter(saved -> saved.isFor(user))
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
                        .filter(saved -> saved.isFor(user))
                        .orElseThrow(() ->
                                new ResponseStatusException(HttpStatus.NOT_FOUND, "Resume analysis not found")
                        );

        return geminiService.generateInterviewQuestions(analysis);
    }

}