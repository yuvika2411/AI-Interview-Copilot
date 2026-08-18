package com.aiinterview.copilot.service;

import com.aiinterview.copilot.dto.InterviewAnswerEvaluationResponse;
import com.aiinterview.copilot.dto.ResumeAnalysisResponse;
import com.aiinterview.copilot.dto.ResumeFeedbackResponse;
import com.aiinterview.copilot.entity.ResumeAnalysis;
import com.google.genai.Client;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.aiinterview.copilot.dto.InterviewQuestionResponse;

import java.util.List;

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

    public ResumeFeedbackResponse generateResumeFeedback(
            ResumeAnalysis analysis) throws IOException {

        String resumeData = objectMapper.writeValueAsString(analysis);

        var response = client.models.generateContent(
                "gemini-2.5-flash",
                """
                Analyze the following structured resume data.
    
                Generate personalized career feedback based ONLY on the
                information present in the resume.
    
                Provide:
                - strengths
                - weaknesses
                - suggestions
                - skillGaps
    
                Guidelines:
                - Strengths should be supported by the candidate's resume.
                - Weaknesses should be realistic and constructive.
                - Suggestions should be practical and actionable.
                - Skill gaps should identify useful skills the candidate
                  can develop based on their current profile.
                - Do not invent experience, skills, certifications, or achievements.
                - Return ONLY valid JSON.
                - Do not use markdown.
                - Do not add explanations.
                - Use empty arrays [] if there is no relevant information.
    
                JSON format:
                {
                  "strengths": [],
                  "weaknesses": [],
                  "suggestions": [],
                  "skillGaps": []
                }
    
                Resume Data:
                """ + resumeData,
                null
        );

        return objectMapper.readValue(
                response.text(),
                ResumeFeedbackResponse.class
        );
    }

    public List<InterviewQuestionResponse> generateInterviewQuestions(
            ResumeAnalysis analysis) throws IOException {

        String resumeData =
                objectMapper.writeValueAsString(analysis);

        var response = client.models.generateContent(
                "gemini-2.5-flash",
                """
                Generate personalized interview questions
                based ONLY on the following resume data.
    
                Generate questions from:
                - Technical skills
                - Projects
                - Work experience
                - Education
                - General HR questions
    
                Guidelines:
                - Questions must be relevant to the candidate's resume.
                - Do not invent technologies or experience.
                - Mix Easy, Medium and Hard difficulty.
                - Return ONLY valid JSON.
                - Do not use markdown.
                - Do not add explanations.
    
                JSON format:
                [
                  {
                    "question": "",
                    "category": "",
                    "difficulty": ""
                  }
                ]
    
                Resume Data:
                """ + resumeData,
                null
        );

        return objectMapper.readValue(
                response.text(),
                objectMapper.getTypeFactory()
                        .constructCollectionType(
                                List.class,
                                InterviewQuestionResponse.class
                        )
        );
    }

    public InterviewAnswerEvaluationResponse evaluateInterviewAnswer(
            String question,
            String answer) throws IOException {

        var response = client.models.generateContent(
                "gemini-2.5-flash",
                """
                Evaluate the candidate's answer to the interview question.
    
                Question:
                """ + question + """

            Candidate Answer:
            """ + answer + """

            Provide:
            - score from 0 to 10
            - strengths
            - weaknesses
            - feedback
            - improvedAnswer

            Guidelines:
            - Evaluate only the given answer.
            - Do not invent information about the candidate.
            - Score the answer based on correctness, relevance,
              clarity and completeness.
            - Provide constructive feedback.
            - The improvedAnswer should be a stronger version
              of the candidate's answer.
            - Return ONLY valid JSON.
            - Do not use markdown.
            - Do not add explanations.

            JSON format:
            {
              "score": 0,
              "strengths": [],
              "weaknesses": [],
              "feedback": "",
              "improvedAnswer": ""
            }
            """,
                null
        );

        return objectMapper.readValue(
                response.text(),
                InterviewAnswerEvaluationResponse.class
        );
    }

}