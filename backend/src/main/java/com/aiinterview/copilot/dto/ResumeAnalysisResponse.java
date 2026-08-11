package com.aiinterview.copilot.dto;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class ResumeAnalysisResponse {
    private String name;
    private String email;
    private List<String> skills;
    private List<ResumeEducation> education;
    private List<ResumeExperience> experience;
    private List<ResumeProject> projects;
    private List<String> certifications;
    private List<String> achievements;
}
