package com.aiinterview.copilot.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RegisterRequest {

    @NotBlank(message = "Name is required")
    @Size(max = 100)
    private String name;

    @Email(message = "Invalid email")
    @NotBlank(message = "Email is required")
    @Size(max = 254)
    private String email;

    @NotBlank
    @Size(min = 6, max = 72)
    private String password;
}
