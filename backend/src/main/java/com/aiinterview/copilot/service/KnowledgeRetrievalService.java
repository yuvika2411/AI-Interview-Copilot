package com.aiinterview.copilot.service;

import com.aiinterview.copilot.entity.QuestionGrounding;
import com.aiinterview.copilot.entity.QuestionGrounding.Reference;
import com.aiinterview.copilot.entity.QuestionGrounding.Status;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mongodb.MongoException;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.ReplaceOptions;
import org.bson.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataAccessException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Service
class KnowledgeRetrievalService {
    static final String COLLECTION = "java_interview_knowledge";
    private static final int LIMIT = 3;

    private final MongoTemplate mongo;
    private final GeminiService gemini;
    private final ObjectMapper mapper;
    private final boolean enabled;
    private final String model;
    private final int dimensions;
    private final String index;
    private final double minimumScore;

    KnowledgeRetrievalService(MongoTemplate mongo, GeminiService gemini, ObjectMapper mapper,
                              @Value("${rag.enabled}") boolean enabled,
                              @Value("${rag.embedding-model}") String model,
                              @Value("${rag.dimensions}") int dimensions,
                              @Value("${rag.index}") String index,
                              @Value("${rag.minimum-score}") double minimumScore) {
        if (model.isBlank() || index.isBlank() || dimensions < 1 || dimensions > 3072
                || !Double.isFinite(minimumScore) || minimumScore < 0 || minimumScore > 1) {
            throw new IllegalArgumentException("Invalid interview retrieval configuration");
        }
        this.mongo = mongo;
        this.gemini = gemini;
        this.mapper = mapper;
        this.enabled = enabled;
        this.model = model;
        this.dimensions = dimensions;
        this.index = index;
        this.minimumScore = minimumScore;
    }

    QuestionGrounding lookup(JavaBackendInterview.QuestionContext context) {
        if (!enabled) {
            return new QuestionGrounding(Status.DISABLED, List.of());
        }
        try {
            List<Reference> references = search(context.topic(), JavaBackendInterview.searchTerms(context));
            return new QuestionGrounding(references.isEmpty() ? Status.NO_MATCH : Status.GROUNDED, references);
        } catch (MongoException | DataAccessException | IllegalStateException ex) {
            return new QuestionGrounding(Status.UNAVAILABLE, List.of());
        }
    }

    List<Reference> search(String topic, List<String> terms) {
        List<Double> vector = embedQuery(topic, terms);
        Document filter = new Document("topic", topic).append("embeddingProfile", embeddingProfile());
        Document search = new Document("index", index).append("path", "embedding").append("queryVector", vector)
                .append("filter", filter).append("numCandidates", 60).append("limit", LIMIT);
        Document fields = new Document("source", 1).append("version", 1).append("excerpt", 1)
                .append("score", new Document("$meta", "vectorSearchScore"));
        List<Reference> references = new ArrayList<>(LIMIT);
        for (Document hit : mongo.getCollection(COLLECTION).aggregate(List.of(
                new Document("$vectorSearch", search), new Document("$project", fields)))
                .maxTime(2, TimeUnit.SECONDS)) {
            if (hit.getDouble("score") >= minimumScore) {
                references.add(new Reference(hit.getString("_id"), hit.getString("source"),
                        hit.getString("version"), hit.getString("excerpt")));
            }
        }
        return List.copyOf(references);
    }

    Ingestion ingest() throws IOException {
        var collection = mongo.getCollection(COLLECTION);
        var chunks = corpus();
        int updated = 0;
        for (Chunk chunk : chunks) {
            String fingerprint = fingerprint(chunk);
            var id = Filters.eq("_id", chunk.id());
            var existing = collection.find(id)
                    .projection(new Document("fingerprint", 1).append("embeddingProfile", 1)).first();
            if (existing != null && fingerprint.equals(existing.getString("fingerprint"))
                    && embeddingProfile().equals(existing.getString("embeddingProfile"))) {
                continue;
            }
            Document indexed = new Document("_id", chunk.id()).append("topic", chunk.topic())
                    .append("source", chunk.source()).append("version", chunk.version()).append("excerpt", chunk.excerpt())
                    .append("embeddingProfile", embeddingProfile()).append("fingerprint", fingerprint)
                    .append("embedding", embedDocument(chunk));
            collection.replaceOne(id, indexed, new ReplaceOptions().upsert(true));
            updated++;
        }
        return new Ingestion(updated, chunks.size() - updated);
    }

    List<Chunk> corpus() throws IOException {
        try (var input = new ClassPathResource("rag/java-backend-v1.json").getInputStream()) {
            List<Chunk> chunks = mapper.readValue(input, new TypeReference<>() {});
            var ids = new HashSet<String>();
            for (Chunk chunk : chunks) {
                if (!ids.add(chunk.id()) || !chunk.id().matches("[a-z0-9-]+") || chunk.excerpt().isBlank()
                        || chunk.excerpt().length() > 650 || !chunk.source().startsWith("https://")
                        || chunk.version().isBlank() || !JavaBackendInterview.isTopic(chunk.topic())) {
                    throw new IllegalStateException("Invalid public knowledge chunk");
                }
            }
            return chunks;
        }
    }

    List<Double> embedDocument(Chunk chunk) {
        return gemini.embed(model, dimensions, "RETRIEVAL_DOCUMENT", documentText(chunk));
    }

    List<Double> embedQuery(String topic, List<String> terms) {
        return gemini.embed(model, dimensions, "RETRIEVAL_QUERY", queryText(topic, terms));
    }

    List<List<Double>> embedDocuments(List<Chunk> chunks) {
        return gemini.embedAll(model, dimensions, "RETRIEVAL_DOCUMENT",
                chunks.stream().map(this::documentText).toList());
    }

    List<List<Double>> embedQueries(List<String> topics, List<List<String>> terms) {
        return gemini.embedAll(model, dimensions, "RETRIEVAL_QUERY",
                java.util.stream.IntStream.range(0, topics.size())
                        .mapToObj(i -> queryText(topics.get(i), terms.get(i))).toList());
    }

    private String documentText(Chunk chunk) {
        return chunk.topic() + "\n" + chunk.excerpt();
    }

    private String queryText(String topic, List<String> terms) {
        return topic + "\n" + String.join(", ", terms);
    }

    String embeddingProfile() {
        return model + ":" + dimensions + ":retrieval-v1";
    }

    double minimumScore() {
        return minimumScore;
    }

    private String fingerprint(Chunk chunk) {
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(String.join("\n",
                    chunk.topic(), chunk.source(), chunk.version(), chunk.excerpt()).getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }

    record Chunk(String id, String topic, String source, String version, String excerpt) {
        Reference reference() {
            return new Reference(id, source, version, excerpt);
        }
    }

    record Ingestion(int updated, int skipped) {
    }
}
