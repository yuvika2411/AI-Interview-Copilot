package com.aiinterview.copilot.service;

import com.aiinterview.copilot.dto.CodingPractice.Problem;
import com.aiinterview.copilot.dto.CodingPractice.Result;
import com.aiinterview.copilot.dto.CodingPractice.Verdict;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.Semaphore;
import static java.nio.charset.StandardCharsets.UTF_8;

@Service
public class CodingJudge {
    private final URI base;
    private final String token;
    private final int language;
    private final ObjectMapper json;
    private final java.util.Map<String, Long> recentRequests = new java.util.HashMap<>();
    private final Semaphore capacity = new Semaphore(4);
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();

    public CodingJudge(@Value("${JUDGE0_URL:}") String url, @Value("${JUDGE0_TOKEN:}") String token,
                       @Value("${JUDGE0_JAVA_LANGUAGE_ID:62}") int language, ObjectMapper json) {
        this.base = url.isBlank() ? null : URI.create(url.replaceAll("/+$", ""));
        this.token = token;
        this.language = language;
        this.json = json;
    }

    public boolean available() { return base != null; }

    Result run(String owner, Problem problem, String code, boolean samplesOnly) {
        if (code == null || code.isBlank() || code.length() > 8000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter Java source of up to 8,000 characters");
        }
        if (!available()) throw unavailable();
        if (samplesOnly && !allowSample(owner)) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Wait briefly before running samples again");
        }
        if (!capacity.tryAcquire()) {
            throw unavailable();
        }
        try {
            var tests = CodingProblems.tests(problem, samplesOnly);
            long deadline = System.nanoTime() + Duration.ofSeconds(35).toNanos();
            var submissions = new java.util.ArrayList<String>();
            for (var test : tests) submissions.add(submit(code, test));
            int passed = 0;
            Verdict verdict = Verdict.PASSED;
            for (String id : submissions) {
                Verdict result = waitForResult(id, deadline);
                if (result == Verdict.PASSED) passed++;
                else if (verdict == Verdict.PASSED || verdict == Verdict.WRONG_ANSWER) verdict = result;
            }
            return new Result("Java", verdict, passed, tests.size());
        } catch (IOException ex) {
            throw unavailable();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw unavailable();
        } finally {
            capacity.release();
        }
    }

    private synchronized boolean allowSample(String owner) {
        long now = System.nanoTime();
        recentRequests.values().removeIf(expiry -> expiry <= now);
        return recentRequests.putIfAbsent(owner, now + Duration.ofSeconds(3).toNanos()) == null;
    }

    private String submit(String code, CodingProblems.TestCase test) throws IOException, InterruptedException {
        var data = Map.of(
                "language_id", language,
                "source_code", encode(code),
                "stdin", encode(test.input()),
                "expected_output", encode(test.output()),
                "cpu_time_limit", 2,
                "wall_time_limit", 5,
                "memory_limit", 262144,
                "max_file_size", 128,
                "enable_network", false);
        var request = request("/submissions?base64_encoded=true&wait=false")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(data)));
        String id = send(request).path("token").asText();
        if (!id.matches("[A-Za-z0-9-]{1,80}")) throw unavailable();
        return id;
    }

    private Verdict waitForResult(String id, long deadline) throws IOException, InterruptedException {
        while (System.nanoTime() < deadline) {
            int status = send(request("/submissions/" + id + "?fields=status").GET()).path("status").path("id").asInt();
            switch (status) {
                case 1, 2 -> Thread.sleep(450);
                case 3 -> { return Verdict.PASSED; }
                case 4 -> { return Verdict.WRONG_ANSWER; }
                case 5 -> { return Verdict.TIMEOUT; }
                case 6 -> { return Verdict.COMPILE_ERROR; }
                case 7, 8, 9, 10, 11, 12 -> { return Verdict.RUNTIME_ERROR; }
                default -> throw unavailable();
            }
        }
        throw unavailable();
    }

    private HttpRequest.Builder request(String path) {
        var request = HttpRequest.newBuilder(URI.create(base + path)).timeout(Duration.ofSeconds(4));
        return token.isBlank() ? request : request.header("X-Auth-Token", token);
    }

    private JsonNode send(HttpRequest.Builder request) throws IOException, InterruptedException {
        var response = http.send(request.build(), HttpResponse.BodyHandlers.ofInputStream());
        try (var body = response.body()) {
            if (response.statusCode() < 200 || response.statusCode() >= 300) throw unavailable();
            JsonNode result = json.readTree(body.readNBytes(16384));
            if (result == null || !result.isObject()) throw unavailable();
            return result;
        }
    }

    private static String encode(String value) { return Base64.getEncoder().encodeToString(value.getBytes(UTF_8)); }
    private static ResponseStatusException unavailable() {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "The isolated code runner is unavailable");
    }
}
