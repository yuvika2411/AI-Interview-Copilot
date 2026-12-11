package com.aiinterview.copilot.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class ResumeEducation {

    @NotNull
    @Size(max = 8000)
    private String institution;
    @NotNull
    @Size(max = 8000)
    private String degree;
    @NotNull
    @Size(max = 8000)
    private String years;
    @NotNull
    @Size(max = 8000)
    private String details;
}