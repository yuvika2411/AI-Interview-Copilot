package com.aiinterview.copilot.dto;

import java.util.List;
import java.util.stream.IntStream;

public final class CodingPractice {
    private CodingPractice() {}

    public enum Mode { MIXED, FUNDAMENTALS_ONLY, CODING_ONLY }
    public enum Kind { FUNDAMENTALS, CODING }
    public enum Verdict { PASSED, WRONG_ANSWER, COMPILE_ERROR, RUNTIME_ERROR, TIMEOUT }
    public record Example(String input, String output, String explanation) {}
    public record Problem(String version, String title, String statement, String format,
                          String constraints, String starterCode, List<Example> samples) {}
    public record Result(String language, Verdict verdict, int passed, int total) {}

    public static List<Kind> plan(Mode mode, int count) {
        if (mode == Mode.MIXED && count < 2) throw new IllegalArgumentException("Mixed rounds need at least two questions");
        return IntStream.range(0, count).mapToObj(index -> switch (mode) {
            case FUNDAMENTALS_ONLY -> Kind.FUNDAMENTALS;
            case CODING_ONLY -> Kind.CODING;
            case MIXED -> index % 2 == 0 ? Kind.FUNDAMENTALS : Kind.CODING;
        }).toList();
    }
}
