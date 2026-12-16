package com.aiinterview.copilot.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.Valid;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class ResumeAnalysisResponse {
    @NotNull
    @Size(max = 8000)
    private String name;
    @NotNull
    @Size(max = 8000)
    private String email;
    @NotNull
    @Size(max = 50)
    private List<@NotNull @Size(max = 2000) String> skills;
    @NotNull
    @Size(max = 50)
    private List<@NotNull @Valid ResumeEducation> education;
    @NotNull
    @Size(max = 50)
    private List<@NotNull @Valid ResumeExperience> experience;
    @NotNull
    @Size(max = 50)
    private List<@NotNull @Valid ResumeProject> projects;
    @NotNull
    @Size(max = 50)
    private List<@NotNull @Size(max = 2000) String> certifications;
    @NotNull
    @Size(max = 50)
    private List<@NotNull @Size(max = 2000) String> achievements;
    @Size(max = 10)
    private List<@NotNull @Size(max = 500) String> professionalLinks;

    public ResumeAnalysisResponse(String name, String email, List<String> skills, List<ResumeEducation> education,
                                  List<ResumeExperience> experience, List<ResumeProject> projects,
                                  List<String> certifications, List<String> achievements) {
        this(name, email, skills, education, experience, projects, certifications, achievements, List.of());
    }
}
