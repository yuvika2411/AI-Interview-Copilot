package com.aiinterview.copilot.dto;

public enum InterviewRound {
    TECHNICAL("Ask about role-relevant debugging, implementation and trade-offs."),
    MANAGERIAL("Ask about prioritization, ownership and stakeholder communication in a student-level scenario."),
    BEHAVIORAL("Ask for a specific example, the student's personal contribution and its outcome."),
    ROLE_SPECIFIC("Ask about realistic daily responsibilities and the supplied job requirements."),
    PRESENTATION("Give a typed presentation prompt with audience and expected structure. Probe decisions and evidence."),
    HR("Ask about motivation, goals, strengths, or learning areas. Ask for a real example.");

    private final String guidance;

    InterviewRound(String guidance) { this.guidance = guidance; }

    public String guidance() { return guidance; }
}
