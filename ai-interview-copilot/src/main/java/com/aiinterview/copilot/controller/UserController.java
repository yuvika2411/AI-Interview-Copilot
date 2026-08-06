package com.aiinterview.copilot.controller;

import com.aiinterview.copilot.dto.LoginRequest;
import com.aiinterview.copilot.dto.LoginResponse;
import com.aiinterview.copilot.dto.RegisterRequest;
import com.aiinterview.copilot.dto.RegisterResponse;
import com.aiinterview.copilot.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
    public String profile() {
        return "JWT Authentication Successful";
    }
}








