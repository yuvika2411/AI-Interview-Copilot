package com.aiinterview.copilot.service;

import com.aiinterview.copilot.dto.RegisterRequest;
import com.aiinterview.copilot.entity.User;
import com.aiinterview.copilot.repository.UserRepository;
import org.springframework.stereotype.Service;

@Service
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository){
        this.userRepository = userRepository;
    }

    public void register(RegisterRequest request){

        User user= new User();
        user.setName(request.getName());
        user.setEmail(request.getEmail());
        user.setPassword(request.getPassword());

        userRepository.save(user);
        System.out.println("User saved successfully!");
    }
}
