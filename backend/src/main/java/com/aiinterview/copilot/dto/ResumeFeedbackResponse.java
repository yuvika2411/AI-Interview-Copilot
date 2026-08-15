package com.aiinterview.copilot.dto;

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
    private List<String> strengths;
    private List<String> weaknesses;
    private List<String> suggestions;
    private List<String> skillGaps;
}
