package com.aiinterview.copilot.controller;

import com.aiinterview.copilot.dto.*;
import com.aiinterview.copilot.entity.User;
import com.aiinterview.copilot.service.UserService;
import com.aiinterview.copilot.service.GoogleSignIn;
import jakarta.validation.Valid;

import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;
    private final GoogleSignIn googleSignIn;
    public UserController(UserService userService, GoogleSignIn googleSignIn) {
        this.userService = userService;
        this.googleSignIn = googleSignIn;
    }

    @PostMapping("/register")
    public ResponseEntity<RegisterResponse> register(@Valid @RequestBody RegisterRequest request){
        RegisterResponse registerResponse= userService.register(request);
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(registerResponse);
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request){
        LoginResponse loginResponse= userService.login(request);
        return ResponseEntity
                .status((HttpStatus.OK))
                .body(loginResponse);
    }

    @PostMapping("/login/google")
    public GoogleSignIn.Result google(@Valid @RequestBody GoogleSignIn.Request request) {
        return googleSignIn.login(request);
    }

    @GetMapping("/profile")
    public ResponseEntity<ProfileResponse> getProfile(@AuthenticationPrincipal User user) {

        ProfileResponse response = userService.getProfile(user);

        return ResponseEntity.ok(response);
    }

    @PutMapping("/profile")
    public ResponseEntity<ProfileResponse> updateProfile(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody UpdateProfileRequest request){

        ProfileResponse response= userService.updateProfile(user,request);
        return ResponseEntity.ok(response);

    }

    @PutMapping("/profile/onboarding")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void finishOnboarding(@AuthenticationPrincipal User user) {
        userService.finishOnboarding(user);
    }

    @PutMapping("/profile/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@AuthenticationPrincipal User user, @Valid @RequestBody PasswordChange request) {
        userService.changePassword(user, request.current(), request.replacement());
    }

    public record PasswordChange(
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 72) String current,
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(min = 6, max = 72) String replacement) {}

    @DeleteMapping("/profile")
    public ResponseEntity<String> deleteProfile(@AuthenticationPrincipal User user) throws IOException {

        userService.deleteProfile(user);
        return ResponseEntity.ok("Account deleted successfully");
    }
}
