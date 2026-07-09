package com.aiinterview.copilot.service;

import com.aiinterview.copilot.dto.RegisterRequest;
import org.springframework.stereotype.Service;

@Service
public class UserService {

    public void register(RegisterRequest request){
        System.out.println("Business Logic Started");
        System.out.println(request.getName());
        System.out.println(request.getEmail());
    }
}
