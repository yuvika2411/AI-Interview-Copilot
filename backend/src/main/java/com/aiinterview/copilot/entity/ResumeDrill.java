package com.aiinterview.copilot.entity;

import com.aiinterview.copilot.dto.PracticeDtos.Assessment;
import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Data
@Document("resume_drills")
@CompoundIndex(name = "resume_drill_owner", def = "{'userId':1,'createdAt':-1}")
public class ResumeDrill {
    @Id
    private String id;
    @Version
    private Long revision;
    private String userId;
    private String bullet;
    private String question;
    private String followUp;
    private Instant createdAt;
    private List<Assessment> answers = new ArrayList<>();
}
