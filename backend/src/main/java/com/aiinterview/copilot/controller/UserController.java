package com.aiinterview.copilot.controller;

import com.aiinterview.copilot.dto.*;
import com.aiinterview.copilot.entity.User;
import com.aiinterview.copilot.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;
    public UserController(UserService userService) {
        this.userService = userService;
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

    @GetMapping("/profile")
    public ResponseEntity<ProfileResponse> getProfile() {

        Authentication authentication =
                SecurityContextHolder
                        .getContext()
                        .getAuthentication();

        User user = (User) authentication.getPrincipal();
        ProfileResponse response = userService.getProfile(user);

        return ResponseEntity.ok(response);
    }

    @PutMapping("/profile")
    public ResponseEntity<ProfileResponse> updateProfile(
            @Valid @RequestBody UpdateProfileRequest request
    ){
        Authentication authentication=
                SecurityContextHolder
                        .getContext()
                        .getAuthentication();

        User user= (User) authentication.getPrincipal();

        ProfileResponse response= userService.updateProfile(user,request);
        return ResponseEntity.ok(response);

    }

    @DeleteMapping("/profile")
    public ResponseEntity<String> deleteProfile() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        User user = (User) authentication.getPrincipal();

        userService.deleteProfile(user);
        return ResponseEntity.ok("Account deleted successfully");
    }
}








