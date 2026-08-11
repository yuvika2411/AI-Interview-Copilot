package com.aiinterview.copilot.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class ResumeEducation {

    private String institution;
    private String degree;
    private String years;
    private String details;
}