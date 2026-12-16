package com.aiinterview.copilot.entity;

import com.aiinterview.copilot.dto.ResumeEducation;
import com.aiinterview.copilot.dto.ResumeAnalysisResponse;
import com.aiinterview.copilot.dto.ResumeExperience;
import com.aiinterview.copilot.dto.ResumeProject;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Document(collection = "resume_analysis")
public class ResumeAnalysis {

    @Id
    private String id;
    private String userId;
    private String sourceFingerprint;
    private ResumeAnalysisResponse confirmedProfile;
    private String targetRole;
    private String name;
    private String email;
    private List<String> skills;
    private List<ResumeEducation> education;
    private List<ResumeExperience> experience;
    private List<ResumeProject> projects;
    private List<String> certifications;
    private List<String> achievements;
    private List<String> professionalLinks;

    public boolean isFor(User user) {
        return java.util.Objects.equals(sourceFingerprint, user.getResumeFingerprint());
    }

}