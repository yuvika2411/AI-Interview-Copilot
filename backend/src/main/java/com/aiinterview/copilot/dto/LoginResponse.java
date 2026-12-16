package com.aiinterview.copilot.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class LoginResponse {

    private String token;
    private String message;
    private boolean needsOnboarding;

    public LoginResponse(String token, String message) {
        this(token, message, false);
    }
}