package com.aiinterview.copilot.service;

import com.aiinterview.copilot.dto.CodingPractice.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import static org.assertj.core.api.Assertions.*;

class CodingJudgeTests {
    @Test
    void mixedPlanPreservesQuestionOrder() {
        assertThat(com.aiinterview.copilot.dto.CodingPractice.plan(Mode.MIXED, 5))
                .containsExactly(Kind.FUNDAMENTALS, Kind.CODING, Kind.FUNDAMENTALS, Kind.CODING, Kind.FUNDAMENTALS);
    }

    @Test
    void mapsPassWrongAnswerCompileFailureAndJudgeOutage() throws Exception {
        var status = new java.util.concurrent.atomic.AtomicInteger(3);
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/submissions", exchange -> {
            try (exchange) {
                if (exchange.getRequestMethod().equals("POST")) {
                    var payload = new ObjectMapper().readTree(exchange.getRequestBody());
                    if (payload.path("enable_network").asBoolean(true)) {
                        exchange.sendResponseHeaders(400, -1);
                        return;
                    }
                }
                byte[] response = (exchange.getRequestMethod().equals("POST") ? "{\"token\":\"fixture\"}"
                        : "{\"status\":{\"id\":" + status.get() + "}}").getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, response.length);
                exchange.getResponseBody().write(response);
            }
        });
        server.start();
        try {
            var judge = new CodingJudge("http://127.0.0.1:" + server.getAddress().getPort(), "", 62, new ObjectMapper());
            var problem = CodingProblems.problem(0);
            assertThat(judge.run("owner", problem, "class Main {}", false).passed()).isEqualTo(4);
            status.set(4);
            assertThat(judge.run("owner", problem, "class Main {}", false).verdict()).isEqualTo(Verdict.WRONG_ANSWER);
            status.set(6);
            assertThat(judge.run("owner", problem, "class Main {}", false).verdict()).isEqualTo(Verdict.COMPILE_ERROR);
            status.set(13);
            assertThatThrownBy(() -> judge.run("owner", problem, "class Main {}", false))
                    .isInstanceOfSatisfying(ResponseStatusException.class, error -> assertThat(error.getStatusCode().value()).isEqualTo(503));
        } finally {
            server.stop(0);
        }
    }
}
