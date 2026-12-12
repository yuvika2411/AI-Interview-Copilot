package com.aiinterview.copilot.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.ReplaceOptions;
import org.bson.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;

@Service
class KnowledgeRetrievalService {
    static final String COLLECTION = "java_interview_knowledge";

    private final MongoTemplate mongo;
    private final GeminiService gemini;
    private final ObjectMapper mapper;
    private final String model;
    private final int dimensions;

    KnowledgeRetrievalService(MongoTemplate mongo, GeminiService gemini, ObjectMapper mapper,
                              @Value("${rag.embedding-model}") String model,
                              @Value("${rag.dimensions}") int dimensions) {
        if (model.isBlank() || dimensions < 1 || dimensions > 3072) {
            throw new IllegalArgumentException("Invalid knowledge embedding configuration");
        }
        this.mongo = mongo;
        this.gemini = gemini;
        this.mapper = mapper;
        this.model = model;
        this.dimensions = dimensions;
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

    private String documentText(Chunk chunk) {
        return chunk.topic() + "\n" + chunk.excerpt();
    }

    String embeddingProfile() {
        return model + ":" + dimensions + ":retrieval-v1";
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
    }

    record Ingestion(int updated, int skipped) {
    }
}
