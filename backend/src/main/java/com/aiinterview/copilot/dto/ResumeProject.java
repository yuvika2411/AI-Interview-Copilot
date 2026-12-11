package com.aiinterview.copilot.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class ResumeProject {

    @NotNull
    @Size(max = 8000)
    private String name;
    @NotNull
    @Size(max = 8000)
    private String years;
    @NotNull
    @Size(max = 50)
    private List<@NotNull @Size(max = 2000) String> technologies;
    @NotNull
    @Size(max = 50)
    private List<@NotNull @Size(max = 2000) String> description;
}