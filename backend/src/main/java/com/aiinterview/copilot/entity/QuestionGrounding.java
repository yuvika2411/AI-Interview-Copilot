package com.aiinterview.copilot.entity;

import java.util.List;

public record QuestionGrounding(Status status, List<Reference> references) {
    public enum Status {
        GROUNDED, DISABLED, UNAVAILABLE, NO_MATCH
    }

    public record Reference(String id, String source, String version, String excerpt) {
    }
}
