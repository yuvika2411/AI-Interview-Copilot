package com.aiinterview.copilot.dto;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UpdateProfileRequest {

    @NotBlank(message = "Name is required")
    @Size(max = 100)
    private String name;
    @Size(max = 120)
    private String headline;
    @Size(max = 100)
    private String location;
    @Size(max = 2000)
    private String summary;
    @Size(max = 30)
    private java.util.List<@NotBlank @Size(max = 60) String> skills;
    @Size(max = 180000)
    private String photo;
}
