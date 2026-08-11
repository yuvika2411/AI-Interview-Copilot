package com.aiinterview.copilot.service;

import com.aiinterview.copilot.dto.ResumeAnalysisResponse;
import com.google.genai.Client;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;

@Service
public class GeminiService {

    private final Client client;
    private final ObjectMapper objectMapper;

    public GeminiService(
            @Value("${gemini.api.key}") String apiKey,
            ObjectMapper objectMapper) {

        this.client = new Client.Builder()
                .apiKey(apiKey)
                .build();

        this.objectMapper = objectMapper;
    }

    public String testGemini(){
        var response=
                client.models.generateContent(
                        "gemini-2.5-flash",
                        "Say hello to my AI Interview Copilot project in one sentence.",
                        null
                );

        return response.text();
    }

    public ResumeAnalysisResponse analyzeResume(String resumeText) throws IOException {

        var response = client.models.generateContent(
                "gemini-2.5-flash",
                """
                Analyze the following resume.
    
                Extract these fields:
                - name
                - email
                - skills
                - education
                - experience
                - projects
                - certifications
                - achievements
    
                Return ONLY valid JSON.
                Do not use markdown.
                Do not add explanations.
                Use empty arrays [] when a section is not present.
                Use empty strings "" when a field is not available.
                Do not invent information that is not present in the resume.
                
                        JSON format:
                        {
                          "name": "",
                          "email": "",
                          "skills": [],
                        
                          "education": [
                            {
                              "institution": "",
                              "degree": "",
                              "years": "",
                              "details": ""
                            }
                          ],
                        
                          "experience": [
                            {
                              "title": "",
                              "company": "",
                              "years": "",
                              "description": []
                            }
                          ],
                        
                          "projects": [
                            {
                              "name": "",
                              "years": "",
                              "technologies": [],
                              "description": []
                            }
                          ],
                        
                          "certifications": [],
                          "achievements": []
                        }
    
                Resume:
                """ + resumeText,
                null
        );

        return objectMapper.readValue(
                response.text(),
                ResumeAnalysisResponse.class
        );
    }
}