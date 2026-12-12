package com.aiinterview.copilot.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mongodb.client.AggregateIterable;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoCursor;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

class AtlasVectorRetrievalTests {
    private final MongoTemplate mongo = mock(MongoTemplate.class);
    private final GeminiService gemini = mock(GeminiService.class);
    @SuppressWarnings("unchecked")
    private final MongoCollection<Document> collection = mock(MongoCollection.class);
    private final KnowledgeRetrievalService retrieval = new KnowledgeRetrievalService(
            mongo, gemini, new ObjectMapper(), true, "gemini-embedding-001", 2, "test-vector", 0.65);

    @Test
    void filtersByTopicAndEmbeddingProfileAndRequestsThreeResultsFromAtlas() {
        atlasReturns(List.of());
        retrieval.search("PERSISTENCE", List.of("PostgreSQL", "query plan"));

        verify(gemini).embed("gemini-embedding-001", 2, "RETRIEVAL_QUERY", "PERSISTENCE\nPostgreSQL, query plan");
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Document>> pipeline = ArgumentCaptor.forClass(List.class);
        verify(collection).aggregate(pipeline.capture());
        Document search = pipeline.getValue().getFirst().get("$vectorSearch", Document.class);
        assertThat(search.getString("index")).isEqualTo("test-vector");
        assertThat(search.getString("path")).isEqualTo("embedding");
        assertThat(search.getInteger("limit")).isEqualTo(3);
        assertThat(search.get("queryVector")).isEqualTo(List.of(0.5, 0.9));
        assertThat(search.get("filter", Document.class)).containsOnly(
                java.util.Map.entry("topic", "PERSISTENCE"),
                java.util.Map.entry("embeddingProfile", "gemini-embedding-001:2:retrieval-v1"));
    }

    @Test
    void preservesAtlasRelevanceOrderForTheThreeReturnedHits() {
        // The IDs are deliberately out of alphabetical order. Atlas supplies relevance order.
        atlasReturns(List.of(hit("sql-isolation", 0.95), hit("jpa-flush", 0.84), hit("sql-indexes", 0.65)));

        assertThat(retrieval.search("PERSISTENCE", List.of("transactions")))
                .extracting(reference -> reference.id())
                .containsExactly("sql-isolation", "jpa-flush", "sql-indexes");
    }

    @Test
    void dropsBelowThresholdHitsWithoutChangingRankOrPublicMetadata() {
        atlasReturns(List.of(hit("sql-indexes", 0.92), hit("jpa-flush", 0.71), hit("sql-isolation", 0.64)));

        var hits = retrieval.search("PERSISTENCE", List.of("indexes"));
        assertThat(hits).extracting(reference -> reference.id()).containsExactly("sql-indexes", "jpa-flush");
        assertThat(hits.getFirst().source()).isEqualTo("https://example.test/reference");
        assertThat(hits.getFirst().version()).isEqualTo("1");
        assertThat(hits.getFirst().excerpt()).isEqualTo("Public excerpt");
    }

    @SuppressWarnings("unchecked")
    private void atlasReturns(List<Document> docs) {
        when(mongo.getCollection(KnowledgeRetrievalService.COLLECTION)).thenReturn(collection);
        when(gemini.embed(anyString(), anyInt(), eq("RETRIEVAL_QUERY"), anyString())).thenReturn(List.of(0.5, 0.9));
        AggregateIterable<Document> aggregate = mock(AggregateIterable.class);
        MongoCursor<Document> cursor = mock(MongoCursor.class);
        var iterator = docs.iterator();
        when(cursor.hasNext()).thenAnswer(call -> iterator.hasNext());
        when(cursor.next()).thenAnswer(call -> iterator.next());
        when(aggregate.maxTime(2, TimeUnit.SECONDS)).thenReturn(aggregate);
        when(aggregate.iterator()).thenReturn(cursor);
        when(collection.aggregate(anyList())).thenReturn(aggregate);
    }

    private Document hit(String id, double score) {
        return new Document("_id", id).append("score", score).append("source", "https://example.test/reference")
                .append("version", "1").append("excerpt", "Public excerpt");
    }
}
