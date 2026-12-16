package com.aiinterview.copilot.service;

import com.aiinterview.copilot.dto.CodingPractice.Example;
import com.aiinterview.copilot.dto.CodingPractice.Problem;
import java.util.List;

final class CodingProblems {
    private CodingProblems() {}

    record TestCase(String input, String output) {}

    private static final List<Problem> PROBLEMS = List.of(
        new Problem("drain-queue-v1", "Drain the notification queue",
                "A worker receives timestamps in increasing order. Count how many adjacent notification arrivals are at least K milliseconds apart.",
                "Read N and K, then N timestamps. Print the number of qualifying adjacent pairs.",
                "1 ≤ N ≤ 100,000. 0 ≤ timestamp ≤ 1,000,000,000. Duplicate timestamps are allowed.",
                """
                import java.util.Scanner;

                public class Main {
                    public static void main(String[] args) {
                        Scanner input = new Scanner(System.in);
                        int count = input.nextInt();
                        int threshold = input.nextInt();
                        // Read the timestamps and print the count.
                    }
                }
                """,
                List.of(new Example("4 100\n0 100 190 320\n", "2", "The gaps of 100 and 130 qualify."))),
        new Problem("cache-span-v1", "Find the longest cache hit streak",
                "Given a sequence of cache outcomes, find the longest contiguous streak of hits.",
                "Read N followed by N values, where 1 is a hit and 0 is a miss. Print the longest streak.",
                "1 ≤ N ≤ 100,000. Each value is 0 or 1.",
                """
                import java.util.Scanner;

                public class Main {
                    public static void main(String[] args) {
                        Scanner input = new Scanner(System.in);
                        int count = input.nextInt();
                        // Read the outcomes and print the longest streak.
                    }
                }
                """,
                List.of(new Example("7\n1 1 0 1 1 1 0\n", "3", "The second uninterrupted streak contains three hits."))));

    static Problem problem(int position) { return PROBLEMS.get(position % PROBLEMS.size()); }
    static int count() { return PROBLEMS.size(); }

    static List<TestCase> tests(Problem problem, boolean samplesOnly) {
        var samples = problem.samples().stream().map(test -> new TestCase(test.input(), test.output())).toList();
        if (samplesOnly) return samples;
        return switch (problem.version()) {
            case "drain-queue-v1" -> List.of(samples.getFirst(),
                    new TestCase("1 1\n0\n", "0"), new TestCase("4 0\n9 9 9 9\n", "3"),
                    new TestCase("4 4\n1 2 3 4\n", "0"));
            case "cache-span-v1" -> List.of(samples.getFirst(),
                    new TestCase("1\n0\n", "0"), new TestCase("4\n1 1 1 1\n", "4"),
                    new TestCase("5\n0 1 0 1 1\n", "2"));
            default -> throw new IllegalArgumentException("Unknown problem version");
        };
    }
}
