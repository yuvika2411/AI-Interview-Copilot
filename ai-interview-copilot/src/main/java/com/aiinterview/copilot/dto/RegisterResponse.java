package com.aiinterview.copilot.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RegisterResponse {
    private String id;
    private String name;
    private String email;
    private String message;

    public RegisterResponse(){}

    public RegisterResponse(String id, String name, String email, String message) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.message = message;
    }
}
