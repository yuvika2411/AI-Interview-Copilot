package com.aiinterview.copilot.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class ProfileResponse {

    private String id;
    private String name;
    private String email;
    private String resumeUrl;
    private String headline;
    private String location;
    private String summary;
    private java.util.List<String> skills;
    private String photo;
    private boolean passwordLogin;

    public ProfileResponse(
            String id,
            String name,
            String email,
            String resumeUrl
    ) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.resumeUrl = resumeUrl;
    }
}
