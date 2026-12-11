package com.aiinterview.copilot.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ResumeFeedbackResponse {
    @NotNull
    @Size(max = 50)
    private List<@NotNull @Size(max = 2000) String> strengths;
    @NotNull
    @Size(max = 50)
    private List<@NotNull @Size(max = 2000) String> weaknesses;
    @NotNull
    @Size(max = 50)
    private List<@NotNull @Size(max = 2000) String> suggestions;
    @NotNull
    @Size(max = 50)
    private List<@NotNull @Size(max = 2000) String> skillGaps;
}
