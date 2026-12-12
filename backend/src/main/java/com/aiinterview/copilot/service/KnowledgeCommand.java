package com.aiinterview.copilot.service;

import com.aiinterview.copilot.entity.QuestionGrounding.Reference;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

@Component
@ConditionalOnProperty(name = "rag.command")
class KnowledgeCommand implements ApplicationRunner {
    private final KnowledgeRetrievalService retrieval;
    private final GeminiService gemini;
    private final ObjectMapper mapper;
    private final String command;

    KnowledgeCommand(KnowledgeRetrievalService retrieval, GeminiService gemini, ObjectMapper mapper,
                     @Value("${rag.command}") String command) {
        this.retrieval = retrieval;
        this.gemini = gemini;
        this.mapper = mapper;
        this.command = command;
    }

    @Override
    public void run(ApplicationArguments args) throws IOException {
        switch (command) {
            case "ingest" -> {
                var result = retrieval.ingest();
                System.out.printf("KNOWLEDGE profile=%s updated=%d skipped=%d%n",
                        retrieval.embeddingProfile(), result.updated(), result.skipped());
            }
            case "evaluate-local" -> evaluate(true);
            case "evaluate-atlas" -> evaluate(false);
            default -> throw new IllegalArgumentException("Use ingest, evaluate-local, or evaluate-atlas");
        }
    }

    private void evaluate(boolean local) throws IOException {
        List<LabeledQuery> labels;
        try (var input = new ClassPathResource("rag/labeled-queries-v1.json").getInputStream()) {
            labels = mapper.readValue(input, new TypeReference<>() {});
        }
        var ranks = new ArrayList<List<Reference>>();
        if (local) {
            var chunks = retrieval.corpus();
            var vectors = retrieval.embedDocuments(chunks);
            var queries = retrieval.embedQueries(labels.stream().map(LabeledQuery::topic).toList(),
                    labels.stream().map(LabeledQuery::terms).toList());
            for (int i = 0; i < labels.size(); i++) {
                ranks.add(localRank(labels.get(i), queries.get(i), chunks, vectors));
            }
        } else {
            for (var label : labels) {
                ranks.add(retrieval.search(label.topic(), label.terms()));
            }
        }

        double total = 0;
        for (int i = 0; i < labels.size(); i++) {
            var label = labels.get(i);
            var ids = ranks.get(i).stream().map(Reference::id).toList();
            double recall = (double) ids.stream().filter(label.relevantIds()::contains).count()
                    / label.relevantIds().size();
            total += recall;
            System.out.printf(Locale.ROOT, "RECALL id=%s relevant=%s top=%s recall=%.3f%n",
                    label.id(), label.relevantIds(), ids, recall);
        }
        System.out.printf(Locale.ROOT, "MEAN_RECALL_AT_3 mode=%s profile=%s n=%d value=%.3f%n",
                local ? "local-exact-cosine" : "atlas", retrieval.embeddingProfile(), labels.size(), total / labels.size());

        int completed = 0;
        int failed = 0;
        int excluded = 0;
        for (int i = 0; i < labels.size(); i++) {
            var label = labels.get(i);
            if (!label.compare()) {
                continue;
            }
            if (ranks.get(i).isEmpty()) {
                excluded++;
                System.out.printf("PAIR_EXCLUDED id=%s reason=no-references%n", label.id());
                continue;
            }
            var context = new JavaBackendInterview.QuestionContext("Java Backend Developer", label.topic(), false,
                    label.terms(), List.of(), List.of(), List.of());
            try {
                var baseline = gemini.generateRoleQuestion(context);
                var grounded = gemini.generateRoleQuestion(context, ranks.get(i));
                System.out.println("PAIR " + mapper.writeValueAsString(new Pair(label.id(), label.topic(),
                        ranks.get(i).stream().map(Reference::id).toList(), baseline.getQuestion(), grounded.getQuestion())));
                completed++;
            } catch (org.springframework.web.server.ResponseStatusException ex) {
                failed++;
                System.out.printf("PAIR_FAILED id=%s http=%d%n", label.id(), ex.getStatusCode().value());
            }
        }
        System.out.printf("PAIR_SUMMARY completed=%d failed=%d excluded=%d%n", completed, failed, excluded);
    }

    private List<Reference> localRank(LabeledQuery label, List<Double> query,
                                     List<KnowledgeRetrievalService.Chunk> chunks, List<List<Double>> vectors) {
        var ranked = new ArrayList<ScoredReference>();
        for (int i = 0; i < chunks.size(); i++) {
            var chunk = chunks.get(i);
            if (label.topic().equals(chunk.topic())) {
                double score = (1 + cosine(query, vectors.get(i))) / 2;
                if (score >= retrieval.minimumScore()) {
                    ranked.add(new ScoredReference(chunk.reference(), score));
                }
            }
        }
        return ranked.stream().sorted(Comparator.comparingDouble(ScoredReference::score).reversed()
                        .thenComparing(hit -> hit.reference().id())).limit(3).map(ScoredReference::reference).toList();
    }

    private double cosine(List<Double> left, List<Double> right) {
        double dot = 0;
        double leftNorm = 0;
        double rightNorm = 0;
        for (int i = 0; i < left.size(); i++) {
            double a = left.get(i);
            double b = right.get(i);
            dot += a * b;
            leftNorm += a * a;
            rightNorm += b * b;
        }
        return dot / Math.sqrt(leftNorm * rightNorm);
    }

    private record LabeledQuery(String id, String topic, List<String> terms, List<String> relevantIds, boolean compare) {
    }

    private record ScoredReference(Reference reference, double score) {
    }

    private record Pair(String id, String topic, List<String> sources, String phase2, String rag) {
    }
}
