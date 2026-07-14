package com.aiinterview.copilot.controller;

import com.aiinterview.copilot.dto.RegisterRequest;
import com.aiinterview.copilot.service.UserService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;
    public UserController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/register")
    public String register(@Valid @RequestBody RegisterRequest request){
        userService.register(request);
        return "User Registered Successfully!";
    }
}








