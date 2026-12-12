package com.aiinterview.copilot.service;

import com.aiinterview.copilot.entity.QuestionGrounding.Status;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mongodb.MongoException;
import com.mongodb.client.AggregateIterable;
import com.mongodb.client.FindIterable;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoCursor;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class KnowledgeRetrievalServiceTests {
    private final MongoTemplate mongo = mock(MongoTemplate.class);
    private final GeminiService gemini = mock(GeminiService.class);
    @SuppressWarnings("unchecked")
    private final MongoCollection<Document> collection = mock(MongoCollection.class);

    @Test
    void passesTopicAndEmbeddingProfileToAtlasAndDropsLowScores() {
        when(mongo.getCollection(KnowledgeRetrievalService.COLLECTION)).thenReturn(collection);
        when(gemini.embed("gemini-embedding-001", 2, "RETRIEVAL_QUERY", "PERSISTENCE\nPostgreSQL"))
                .thenReturn(List.of(0.5, 0.9));
        mockHits(List.of(hit("sql-indexes", 0.89), hit("jpa-flush", 0.60)));
        var result = service(true).lookup(context());
        assertThat(result.status()).isEqualTo(Status.GROUNDED);
        assertThat(result.references()).extracting(reference -> reference.id()).containsExactly("sql-indexes");
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Document>> pipeline = ArgumentCaptor.forClass(List.class);
        verify(collection).aggregate(pipeline.capture());
        Document stage = pipeline.getValue().getFirst().get("$vectorSearch", Document.class);
        assertThat(stage.getString("index")).isEqualTo("test-vector");
        assertThat(stage.getInteger("limit")).isEqualTo(3);
        assertThat(stage.get("queryVector")).isEqualTo(List.of(0.5, 0.9));
        assertThat(stage.get("filter", Document.class)).containsEntry("topic", "PERSISTENCE")
                .containsEntry("embeddingProfile", "gemini-embedding-001:2:retrieval-v1");
    }

    @Test
    void separatesDisabledUnavailableAndEmptyFallbacks() {
        assertThat(service(false).lookup(context()).status()).isEqualTo(Status.DISABLED);
        verifyNoInteractions(gemini, mongo);
        when(gemini.embed(anyString(), anyInt(), anyString(), anyString()))
                .thenThrow(new IllegalStateException("timeout")).thenReturn(List.of(1.0, 2.0));
        assertThat(service(true).lookup(context()).status()).isEqualTo(Status.UNAVAILABLE);
        when(mongo.getCollection(KnowledgeRetrievalService.COLLECTION)).thenReturn(collection);
        when(collection.aggregate(anyList())).thenThrow(new MongoException("index unavailable"));
        assertThat(service(true).lookup(context()).status()).isEqualTo(Status.UNAVAILABLE);
        doReturn(emptyHits()).when(collection).aggregate(anyList());
        assertThat(service(true).lookup(context()).status()).isEqualTo(Status.NO_MATCH);
    }

    @Test
    void ingestionEmbedsNewChunksAndSkipsUnchangedContentWithMatchingProfile() throws Exception {
        when(mongo.getCollection(KnowledgeRetrievalService.COLLECTION)).thenReturn(collection);
        @SuppressWarnings("unchecked") FindIterable<Document> found = mock(FindIterable.class);
        when(collection.find(any(org.bson.conversions.Bson.class))).thenReturn(found);
        when(found.projection(any(org.bson.conversions.Bson.class))).thenReturn(found);
        when(gemini.embed(anyString(), eq(2), eq("RETRIEVAL_DOCUMENT"), anyString())).thenReturn(List.of(0.4, 0.5));
        var lookup = service(true);
        assertThat(lookup.corpus()).hasSize(20);
        assertThat(lookup.ingest()).isEqualTo(new KnowledgeRetrievalService.Ingestion(20, 0));
        var saved = ArgumentCaptor.forClass(Document.class);
        verify(collection, times(20)).replaceOne(any(org.bson.conversions.Bson.class), saved.capture(),
                any(com.mongodb.client.model.ReplaceOptions.class));
        var records = new ArrayList<>(saved.getAllValues());
        when(found.first()).thenAnswer(call -> records.removeFirst());
        assertThat(lookup.ingest()).isEqualTo(new KnowledgeRetrievalService.Ingestion(0, 20));
        var changed = new ArrayList<>(saved.getAllValues());
        changed.getFirst().put("fingerprint", "previous-content");
        doAnswer(call -> changed.removeFirst()).when(found).first();
        assertThat(lookup.ingest()).isEqualTo(new KnowledgeRetrievalService.Ingestion(1, 19));
        verify(gemini, times(21)).embed(anyString(), eq(2), eq("RETRIEVAL_DOCUMENT"), anyString());
    }

    @Test
    void batchEmbeddingsUseProductionProfileAndPreserveInputOrder() {
        var one = new KnowledgeRetrievalService.Chunk("one", "JAVA", "https://example.test", "1", "Maps");
        var two = new KnowledgeRetrievalService.Chunk("two", "API", "https://example.test", "1", "Retries");
        var documentVectors = List.of(List.of(1.0, 0.0), List.of(0.0, 1.0));
        var queryVectors = List.of(List.of(0.8, 0.2), List.of(0.1, 0.9));
        when(gemini.embedAll("gemini-embedding-001", 2, "RETRIEVAL_DOCUMENT", List.of("JAVA\nMaps", "API\nRetries")))
                .thenReturn(documentVectors);
        when(gemini.embedAll("gemini-embedding-001", 2, "RETRIEVAL_QUERY", List.of("JAVA\nHashMap", "API\nHTTP, REST")))
                .thenReturn(queryVectors);

        var retrieval = service(true);
        assertThat(retrieval.embedDocuments(List.of(one, two))).containsExactlyElementsOf(documentVectors);
        assertThat(retrieval.embedQueries(List.of("JAVA", "API"), List.of(List.of("HashMap"), List.of("HTTP", "REST"))))
                .containsExactlyElementsOf(queryVectors);
    }

    private KnowledgeRetrievalService service(boolean enabled) {
        return new KnowledgeRetrievalService(mongo, gemini, new ObjectMapper(), enabled,
                "gemini-embedding-001", 2, "test-vector", 0.65);
    }

    private JavaBackendInterview.QuestionContext context() {
        return new JavaBackendInterview.QuestionContext("Java Backend Developer", "PERSISTENCE",
                false, List.of("PostgreSQL"), List.of(), List.of(), List.of());
    }

    private Document hit(String id, double score) {
        return new Document("_id", id).append("score", score).append("source", "https://example.test")
                .append("version", "1").append("excerpt", "Public knowledge");
    }

    private void mockHits(List<Document> docs) {
        doReturn(hits(docs)).when(collection).aggregate(anyList());
    }

    private AggregateIterable<Document> emptyHits() {
        return hits(List.of());
    }

    @SuppressWarnings("unchecked")
    private AggregateIterable<Document> hits(List<Document> docs) {
        AggregateIterable<Document> aggregate = mock(AggregateIterable.class);
        MongoCursor<Document> cursor = mock(MongoCursor.class);
        var iterator = docs.iterator();
        when(cursor.hasNext()).thenAnswer(call -> iterator.hasNext());
        when(cursor.next()).thenAnswer(call -> iterator.next());
        when(aggregate.maxTime(2, TimeUnit.SECONDS)).thenReturn(aggregate);
        when(aggregate.iterator()).thenReturn(cursor);
        return aggregate;
    }
}
