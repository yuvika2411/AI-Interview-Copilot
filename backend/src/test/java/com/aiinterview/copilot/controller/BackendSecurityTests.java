package com.aiinterview.copilot.controller;

import com.aiinterview.copilot.config.SecurityConfig;
import com.aiinterview.copilot.entity.User;
import com.aiinterview.copilot.repository.UserRepository;
import com.aiinterview.copilot.security.JwtAuthenticationFilter;
import com.aiinterview.copilot.service.CustomUserDetailsService;
import com.aiinterview.copilot.service.InterviewService;
import com.aiinterview.copilot.service.JwtService;
import com.aiinterview.copilot.service.ResumeParserService;
import com.aiinterview.copilot.service.ResumeService;
import com.aiinterview.copilot.service.UserService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.Date;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {ResumeController.class, UserController.class, InterviewController.class},
        properties = "jwt.secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class, ResumeParserService.class})
@ExtendWith(OutputCaptureExtension.class)
class BackendSecurityTests {

    @Autowired MockMvc mvc;
    @Autowired JwtService jwt;
    @MockitoBean UserRepository users;
    @MockitoBean CustomUserDetailsService userDetails;
    @MockitoBean UserService userService;
    @MockitoBean com.aiinterview.copilot.service.GoogleSignIn googleSignIn;
    @MockitoBean ResumeService resumes;
    @MockitoBean InterviewService interviews;

    @Test
    void anonymousRequestsCannotParseOrAnalyze() throws Exception {
        var file = new MockMultipartFile("file", "resume.pdf", "application/pdf", new byte[]{1});
        for (String path : new String[]{"/resume/parse", "/resume/analyze", "/resume"}) {
            mvc.perform(multipart("/api/users" + path).file(file)).andExpect(status().isUnauthorized());
        }
        verifyNoInteractions(resumes);
    }

    @Test
    void malformedExpiredAndWronglySignedTokensReturnUnauthorized() throws Exception {
        byte[] otherKey = new byte[32];
        otherKey[0] = 1;
        for (String token : new String[]{"not-a-token", signed(new byte[32], -60), signed(otherKey, 60)}) {
            mvc.perform(get("/api/users/profile").header("Authorization", "Bearer " + token))
                    .andExpect(status().isUnauthorized());
        }
        verifyNoInteractions(users);
    }

    @Test
    void removedGeminiRouteIsUnavailableForAnAuthenticatedUser() throws Exception {
        mvc.perform(get("/api/users/gemini-test").header("Authorization", authorization()))
                .andExpect(status().isNotFound());
    }

    @Test
    void deletedUserTokenCannotAuthenticate() throws Exception {
        mvc.perform(get("/api/users/profile")
                        .header("Authorization", "Bearer " + jwt.generateToken("deleted")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void validatesPublicRegistrationAndAuthenticatedAnswerPayloads() throws Exception {
        mvc.perform(post("/api/users/register").contentType("application/json")
                        .content("""
                                {"name":"Student","email":"student@example.test"}
                                """))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/users/interview/evaluate").contentType("application/json")
                        .header("Authorization", authorization()).content("""
                                {"interviewId":"session-id","answer":" "}
                                """))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(userService, interviews);
    }

    @Test
    void authenticatedParserRejectsContentEvenWithPdfMimeType() throws Exception {
        mvc.perform(multipart("/api/users/resume/parse")
                        .file(new MockMultipartFile("file", "resume.pdf", "application/pdf", "fake".getBytes()))
                        .header("Authorization", authorization()))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void validationDoesNotEchoOrLogRejectedPasswords(CapturedOutput output) throws Exception {
        String rejectedPassword = "synthetic-rejected-password".repeat(4);
        var result = mvc.perform(post("/api/users/register").contentType("application/json")
                        .content("""
                                {"name":"Student","email":"student@example.test","password":"%s"}
                                """.formatted(rejectedPassword)))
                .andExpect(status().isBadRequest())
                .andReturn();

        assertThat(result.getResponse().getContentAsString()).contains("password").doesNotContain(rejectedPassword);
        assertThat(output.getAll()).doesNotContain(rejectedPassword);
    }

    @Test
    void phaseOneRoutesEnforceAuthenticationAndSubmissionRequiresQuestionId() throws Exception {
        for (String path : new String[]{"/history", "/session-id/results", "/session-id/live"}) {
            mvc.perform(get("/api/users/interview" + path)).andExpect(status().isUnauthorized());
        }
        mvc.perform(post("/api/users/interview/session-id/abandon")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/users/interview/session-id/questions/question-id/retry"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/users/interview/evaluate").contentType("application/json")
                        .header("Authorization", authorization()).content("""
                                {"interviewId":"session-id","answer":"A valid answer"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .jsonPath("$.fields[0]").value("questionId"));
        verifyNoInteractions(interviews);
    }


    @Test
    void interviewStartAcceptsLegacyRequestAndValidatesRoleContext() throws Exception {
        String header = authorization();
        mvc.perform(post("/api/users/interview/start").param("totalQuestions", "2").header("Authorization", header))
                .andExpect(status().isOk());
        mvc.perform(post("/api/users/interview/start").param("totalQuestions", "2").header("Authorization", header)
                        .contentType("application/json").content("""
                                {"role":"JAVA_BACKEND_DEVELOPER","jobDescription":"Spring Boot and PostgreSQL"}
                                """))
                .andExpect(status().isOk());
        mvc.perform(post("/api/users/interview/start").param("totalQuestions", "2").header("Authorization", header)
                        .contentType("application/json").content("""
                                {"role":"Frontend Developer","jobDescription":"React and TypeScript"}
                                """))
                .andExpect(status().isOk());
        mvc.perform(post("/api/users/interview/start").param("totalQuestions", "2").header("Authorization", header)
                        .contentType("application/json").content("""
                                {"role":"%s"}
                                """.formatted("R".repeat(121))))
                .andExpect(status().isBadRequest());
        org.mockito.Mockito.verify(interviews).startInterview(
                org.mockito.ArgumentMatchers.any(User.class), org.mockito.ArgumentMatchers.eq(2),
                org.mockito.ArgumentMatchers.isNull(), org.mockito.ArgumentMatchers.isNull());
        org.mockito.Mockito.verify(interviews).startInterview(
                org.mockito.ArgumentMatchers.any(User.class), org.mockito.ArgumentMatchers.eq(2),
                org.mockito.ArgumentMatchers.eq("JAVA_BACKEND_DEVELOPER"),
                org.mockito.ArgumentMatchers.eq("Spring Boot and PostgreSQL"));
        org.mockito.Mockito.verify(interviews).startInterview(
                org.mockito.ArgumentMatchers.any(User.class), org.mockito.ArgumentMatchers.eq(2),
                org.mockito.ArgumentMatchers.eq("Frontend Developer"),
                org.mockito.ArgumentMatchers.eq("React and TypeScript"));
    }

    private String authorization() {
        User user = new User();
        user.setId("user-id");
        when(users.findById(user.getId())).thenReturn(Optional.of(user));
        return "Bearer " + jwt.generateToken(user.getId());
    }

    private String signed(byte[] key, long expirySeconds) {
        return Jwts.builder().subject("user-id").expiration(Date.from(Instant.now().plusSeconds(expirySeconds)))
                .signWith(Keys.hmacShaKeyFor(key)).compact();
    }
}
