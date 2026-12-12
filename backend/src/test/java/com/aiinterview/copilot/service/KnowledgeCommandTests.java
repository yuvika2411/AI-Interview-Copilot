package com.aiinterview.copilot.service;

import com.aiinterview.copilot.entity.QuestionGrounding.Reference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.aiinterview.copilot.dto.InterviewQuestionResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(OutputCaptureExtension.class)
class KnowledgeCommandTests {
    private final KnowledgeRetrievalService retrieval = mock(KnowledgeRetrievalService.class);
    private final GeminiService gemini = mock(GeminiService.class);

    @Test
    void localEvaluationLabelsExactCosineUsesBatchEmbeddingsAndReportsExclusions(CapturedOutput output) throws Exception {
        var chunks = List.of(
                new KnowledgeRetrievalService.Chunk("java-hashmap", "JAVA", "https://example.test", "1", "Maps"),
                new KnowledgeRetrievalService.Chunk("java-concurrency", "JAVA", "https://example.test", "1", "Threads"),
                new KnowledgeRetrievalService.Chunk("sql-indexes", "PERSISTENCE", "https://example.test", "1", "Indexes"));
        when(retrieval.corpus()).thenReturn(chunks);
        when(retrieval.embedDocuments(chunks)).thenReturn(List.of(List.of(1.0, 0.0), List.of(0.8, 0.6), List.of(-1.0, 0.0)));
        when(retrieval.embedQueries(anyList(), anyList())).thenReturn(Collections.nCopies(12, List.of(1.0, 0.0)));
        when(retrieval.minimumScore()).thenReturn(0.65);
        when(retrieval.embeddingProfile()).thenReturn("stub:2:retrieval-v1");
        stubQuestions();

        new KnowledgeCommand(retrieval, gemini, new ObjectMapper(), "evaluate-local").run(null);

        assertThat(output.toString())
                .contains("MEAN_RECALL_AT_3 mode=local-exact-cosine profile=stub:2:retrieval-v1 n=12")
                .contains("RECALL id=j3 relevant=[java-concurrency, java-hashmap] top=[java-hashmap, java-concurrency] recall=1.000")
                .contains("PAIR_EXCLUDED id=p1 reason=no-references")
                .contains("PAIR_SUMMARY completed=1 failed=0 excluded=4")
                .doesNotContain("mode=atlas", "PAIR_FAILED");
        verify(retrieval).embedDocuments(chunks);
        verify(retrieval).embedQueries(argThat(topics -> topics.size() == 12), argThat(terms -> terms.size() == 12));
        verify(retrieval, never()).search(anyString(), anyList());
        verify(gemini).generateRoleQuestion(any(), eq(List.of(chunks.get(0).reference(), chunks.get(1).reference())));
    }

    @Test
    void atlasEvaluationLabelsAtlasAndSeparatesFailedFromExcludedComparisons(CapturedOutput output) throws Exception {
        var rest = new Reference("rest-idempotency", "https://example.test", "1", "Retries");
        var sql = new Reference("sql-indexes", "https://example.test", "1", "Indexes");
        when(retrieval.search(anyString(), anyList())).thenAnswer(invocation -> {
            String topic = invocation.getArgument(0);
            return switch (topic) {
                case "API" -> List.of(rest);
                case "PERSISTENCE" -> List.of(sql);
                default -> List.of();
            };
        });
        when(retrieval.embeddingProfile()).thenReturn("stub:2:retrieval-v1");
        stubQuestions();
        when(gemini.generateRoleQuestion(any(), eq(List.of(sql))))
                .thenThrow(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE));

        new KnowledgeCommand(retrieval, gemini, new ObjectMapper(), "evaluate-atlas").run(null);

        assertThat(output.toString())
                .contains("MEAN_RECALL_AT_3 mode=atlas profile=stub:2:retrieval-v1 n=12")
                .contains("PAIR {\"id\":\"a1\"")
                .contains("PAIR_FAILED id=p1 http=503")
                .contains("PAIR_EXCLUDED id=t1 reason=no-references")
                .contains("PAIR_SUMMARY completed=1 failed=1 excluded=3")
                .doesNotContain("local-exact-cosine", "PAIR {\"id\":\"p1\"");
        verify(retrieval, times(12)).search(anyString(), anyList());
        verify(retrieval, never()).embedDocuments(anyList());
        verify(retrieval, never()).embedQueries(anyList(), anyList());
    }

    private void stubQuestions() throws Exception {
        when(gemini.generateRoleQuestion(any()))
                .thenReturn(new InterviewQuestionResponse("Baseline question?", "Java", "Easy"));
        when(gemini.generateRoleQuestion(any(), anyList()))
                .thenReturn(new InterviewQuestionResponse("Grounded question?", "Java", "Easy"));
    }
}
