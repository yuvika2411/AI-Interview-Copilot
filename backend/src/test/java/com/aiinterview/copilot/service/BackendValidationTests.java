package com.aiinterview.copilot.service;

import com.aiinterview.copilot.dto.InterviewAnswerEvaluationResponse;
import com.aiinterview.copilot.dto.ResumeAnalysisResponse;
import com.aiinterview.copilot.dto.RegisterRequest;
import com.aiinterview.copilot.entity.User;
import com.aiinterview.copilot.repository.InterviewRepository;
import com.aiinterview.copilot.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.validation.Validation;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class BackendValidationTests {

    @Test
    void readsPdfByContentAndBoundsPageCount() throws IOException {
        ResumeParserService parser = new ResumeParserService();
        var valid = new MockMultipartFile("file", "resume.bin", "application/octet-stream", pdf(1));
        assertThat(parser.extractText(valid)).isBlank();
        var oversized = new MockMultipartFile("file", "resume.pdf", "application/pdf", pdf(21));
        assertThatThrownBy(() -> parser.validatePdf(oversized))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE));
    }

    @Test
    void validatesEveryRequiredGeminiRubricScoreWithoutSendingRequests() throws Exception {
        var mapper = new ObjectMapper();
        try (var validation = Validation.buildDefaultValidatorFactory()) {
            var service = new GeminiService("synthetic-test-key", "test-model", 500, mapper, validation.getValidator());
            var evaluation = mapper.constructType(InterviewAnswerEvaluationResponse.class);
            var payload = (ObjectNode) mapper.readTree("""
                    {"rubricScores":{"correctness":0,"relevance":10,"clarity":7,"completeness":8},
                    "strengths":[],"weaknesses":[],"feedback":"Useful","improvedAnswer":"Example"}
                    """);
            InterviewAnswerEvaluationResponse valid = service.parseResponse(payload.toString(), evaluation);
            assertThat(valid.getRubricScores().average()).isEqualTo(6.25);

            for (String field : java.util.List.of("correctness", "relevance", "clarity", "completeness")) {
                var missing = payload.deepCopy();
                ((ObjectNode) missing.get("rubricScores")).remove(field);
                assertBadGeminiResponse(() -> service.parseResponse(missing.toString(), evaluation));
                for (String raw : java.util.List.of("null", "-1", "11", "2.7", "\"4\"")) {
                    var invalid = payload.deepCopy();
                    ((ObjectNode) invalid.get("rubricScores")).set(field, mapper.readTree(raw));
                    assertBadGeminiResponse(() -> service.parseResponse(invalid.toString(), evaluation));
                }
            }
            var missingRubric = payload.deepCopy();
            missingRubric.remove("rubricScores");
            var malformedFeedback = payload.deepCopy().put("feedback", 3);
            for (String invalid : java.util.List.of("", "broken", "null", missingRubric.toString(),
                    malformedFeedback.toString(), payload + "{}")) {
                assertBadGeminiResponse(() -> service.parseResponse(invalid, evaluation));
            }
            assertBadGeminiResponse(() -> service.parseResponse("""
                    {"name":"","email":"","skills":[],"education":[{}],"experience":[],
                     "projects":[],"certifications":[],"achievements":[]}
                    """, mapper.constructType(ResumeAnalysisResponse.class)));
        }
    }

    @Test
    void normalizesEmailAndMapsDatabaseDuplicateToConflict() {
        UserRepository users = mock(UserRepository.class);
        PasswordEncoder passwords = mock(PasswordEncoder.class);
        var service = new UserService(users, passwords, mock(JwtService.class), mock(AuthenticationManager.class),
                mock(ResumeService.class), mock(InterviewRepository.class), mock(StudentPracticeService.class),
                mock(org.springframework.data.mongodb.core.MongoTemplate.class));
        var request = new RegisterRequest();
        request.setName("Student");
        request.setEmail("Student@Example.Test");
        request.setPassword("test-password");
        when(users.insert(any(User.class))).thenAnswer(call -> call.getArgument(0))
                .thenThrow(new DuplicateKeyException("synthetic duplicate"));
        assertThat(service.register(request).getEmail()).isEqualTo("student@example.test");
        assertThatThrownBy(() -> service.register(request))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    void accountDeletionKeepsAccountAvailableForRetryIfResumeCleanupFails() throws IOException {
        UserRepository users = mock(UserRepository.class);
        var resumes = mock(ResumeService.class);
        var interviews = mock(InterviewRepository.class);
        var service = new UserService(users, mock(PasswordEncoder.class), mock(JwtService.class),
                mock(AuthenticationManager.class), resumes, interviews, mock(StudentPracticeService.class),
                mock(org.springframework.data.mongodb.core.MongoTemplate.class));
        var user = new User();
        user.setId("user-id");
        doThrow(new IOException("synthetic storage error")).doNothing().when(resumes).deleteResume(user);

        assertThatThrownBy(() -> service.deleteProfile(user)).isInstanceOf(IOException.class);
        verifyNoInteractions(interviews, users);
        service.deleteProfile(user);
        var order = inOrder(resumes, interviews, users);
        order.verify(resumes, times(2)).deleteResume(user);
        order.verify(interviews).deleteByUserId("user-id");
        order.verify(users).deleteById("user-id");
    }

    private void assertBadGeminiResponse(org.assertj.core.api.ThrowableAssert.ThrowingCallable operation) {
        assertThatThrownBy(operation).isInstanceOfSatisfying(ResponseStatusException.class,
                error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY));
    }

    private byte[] pdf(int pages) throws IOException {
        try (var document = new PDDocument(); var bytes = new ByteArrayOutputStream()) {
            for (int i = 0; i < pages; i++) {
                document.addPage(new PDPage());
            }
            document.save(bytes);
            return bytes.toByteArray();
        }
    }
}
