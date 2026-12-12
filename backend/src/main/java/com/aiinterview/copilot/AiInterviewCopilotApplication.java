package com.aiinterview.copilot;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class AiInterviewCopilotApplication {

	public static void main(String[] args) {
        var context = SpringApplication.run(AiInterviewCopilotApplication.class, args);
        if (context.getEnvironment().containsProperty("rag.command")) {
            context.close();
        }
	}

}
