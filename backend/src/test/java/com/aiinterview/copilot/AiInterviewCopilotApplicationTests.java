package com.aiinterview.copilot;

import com.aiinterview.copilot.repository.InterviewRepository;
import com.aiinterview.copilot.repository.ResumeAnalysisRepository;
import com.aiinterview.copilot.repository.UserRepository;
import com.aiinterview.copilot.service.CloudinaryService;
import com.aiinterview.copilot.service.GeminiService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(properties = {
        "spring.data.mongodb.auto-index-creation=false",
        "spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.mongo.MongoAutoConfiguration,"
                + "org.springframework.boot.autoconfigure.data.mongo.MongoDataAutoConfiguration,"
                + "org.springframework.boot.autoconfigure.data.mongo.MongoRepositoriesAutoConfiguration",
        "jwt.secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "cloudinary.cloud-name=test-cloud",
        "cloudinary.api-key=test-key",
        "cloudinary.api-secret=test-secret"
})
class AiInterviewCopilotApplicationTests {

    @MockitoBean org.springframework.data.mongodb.core.MongoTemplate mongoTemplate;
    @MockitoBean UserRepository users;
    @MockitoBean ResumeAnalysisRepository analyses;
    @MockitoBean InterviewRepository interviews;
    @MockitoBean CloudinaryService cloudinary;
    @MockitoBean GeminiService gemini;

    @Test
    void contextLoads() {
    }
}
