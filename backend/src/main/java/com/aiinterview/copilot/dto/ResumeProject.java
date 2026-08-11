package com.aiinterview.copilot.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class ResumeProject {

    private String name;
    private String years;
    private List<String> technologies;
    private List<String> description;
}