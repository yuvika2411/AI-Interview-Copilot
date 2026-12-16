package com.aiinterview.copilot.entity;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Getter
@Setter
@Document(collection="users")
@NoArgsConstructor
@AllArgsConstructor
public class User {
    @Id
    private String id;

    private String name;
    @Indexed(name = "user_email_unique", unique = true, collation = "{ 'locale': 'en', 'strength': 2 }")
    private String email;
    @Indexed(name = "user_google_subject_unique", unique = true, sparse = true)
    private String googleSubject;
    private String password;
    private Boolean onboardingComplete;
    private String headline;
    private String location;
    private String summary;
    private java.util.List<String> skills;
    private String photo;
    private String resumeUrl;
    private String resumePublicId;
    private String resumeFingerprint;
    
}
