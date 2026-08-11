package com.aiinterview.copilot.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class ResumeExperience {

    private String title;
    private String company;
    private String years;
    private List<String> description;
}