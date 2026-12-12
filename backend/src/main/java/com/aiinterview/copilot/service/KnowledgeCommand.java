package com.aiinterview.copilot.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
@ConditionalOnProperty(name = "rag.command")
class KnowledgeCommand implements ApplicationRunner {
    private final KnowledgeRetrievalService retrieval;
    private final String command;

    KnowledgeCommand(KnowledgeRetrievalService retrieval,
                     @Value("${rag.command}") String command) {
        this.retrieval = retrieval;
        this.command = command;
    }

    @Override
    public void run(ApplicationArguments args) throws IOException {
        if (!"ingest".equals(command)) {
            throw new IllegalArgumentException("Use ingest as the knowledge command");
        }
        var result = retrieval.ingest();
        System.out.printf("KNOWLEDGE profile=%s updated=%d skipped=%d%n",
                retrieval.embeddingProfile(), result.updated(), result.skipped());
    }
}
