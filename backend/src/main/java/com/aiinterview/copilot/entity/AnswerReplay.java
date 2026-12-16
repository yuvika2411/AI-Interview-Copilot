package com.aiinterview.copilot.entity;

import com.aiinterview.copilot.dto.PracticeDtos.Assessment;
import com.aiinterview.copilot.dto.PracticeDtos.Comparison;
import com.aiinterview.copilot.dto.PracticeDtos.Source;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;
import java.time.Instant;

@Document("answer_replays")
@CompoundIndex(name = "answer_replay_owner", def = "{'userId':1,'createdAt':-1}")
public record AnswerReplay(@Id String id, String userId, Source source, String sourceId, String questionId,
                           String question, Assessment before, Assessment after,
                           Comparison comparison, Instant createdAt) {}
