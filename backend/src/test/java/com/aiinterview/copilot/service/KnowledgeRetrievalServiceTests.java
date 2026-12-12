package com.aiinterview.copilot.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mongodb.client.FindIterable;
import com.mongodb.client.MongoCollection;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class KnowledgeRetrievalServiceTests {
    private final MongoTemplate mongo = mock(MongoTemplate.class);
    private final GeminiService gemini = mock(GeminiService.class);
    @SuppressWarnings("unchecked")
    private final MongoCollection<Document> collection = mock(MongoCollection.class);

    @Test
    void ingestionEmbedsNewChunksAndSkipsUnchangedContentWithMatchingProfile() throws Exception {
        when(mongo.getCollection(KnowledgeRetrievalService.COLLECTION)).thenReturn(collection);
        @SuppressWarnings("unchecked") FindIterable<Document> found = mock(FindIterable.class);
        when(collection.find(any(org.bson.conversions.Bson.class))).thenReturn(found);
        when(found.projection(any(org.bson.conversions.Bson.class))).thenReturn(found);
        when(gemini.embed(anyString(), eq(2), eq("RETRIEVAL_DOCUMENT"), anyString())).thenReturn(List.of(0.4, 0.5));
        var lookup = new KnowledgeRetrievalService(mongo, gemini, new ObjectMapper(), "gemini-embedding-001", 2, "test-vector", 0.65);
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

}
