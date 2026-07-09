package com.aiinterview.copilot.controller;

import com.aiinterview.copilot.dto.RegisterRequest;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
public class UserController {

    @PostMapping("/register")
    public String register(@RequestBody RegisterRequest request){
        System.out.println(request.getName());
        System.out.println(request.getEmail());
        return "User Registered Successfully!";
    }
}








