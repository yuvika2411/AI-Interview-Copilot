package com.aiinterview.copilot.service;

import com.aiinterview.copilot.dto.LoginRequest;
import com.aiinterview.copilot.dto.LoginResponse;
import com.aiinterview.copilot.dto.RegisterRequest;
import com.aiinterview.copilot.dto.RegisterResponse;
import com.aiinterview.copilot.entity.User;
import com.aiinterview.copilot.exception.InvalidCredentialsException;
import com.aiinterview.copilot.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public UserService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder, JwtService jwtService) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService= jwtService;
    }

    public RegisterResponse register(RegisterRequest request){
        User existingUser = userRepository.findByEmail(request.getEmail());

        if (existingUser != null) {
            throw new RuntimeException("Email already exists");
        }

        User user= new User();
        user.setName(request.getName());
        user.setEmail(request.getEmail());
        user.setPassword(passwordEncoder.encode(request.getPassword()));

        User savedUser= userRepository.save(user);

        return new RegisterResponse(
                savedUser.getId(),
                savedUser.getName(),
                savedUser.getEmail(),
                "User Registered Successfully"
        );
    }

    public LoginResponse login(LoginRequest request){
        User user = userRepository.findByEmail(request.getEmail());

        if(user==null){
            throw new InvalidCredentialsException("Invalid email or password");
        }
        if(!passwordEncoder.matches(request.getPassword(), user.getPassword())){
            throw new InvalidCredentialsException("Invalid email or password");
        }

        String token = jwtService.generateToken(user.getEmail());
        return new LoginResponse(
                token,
                "User Logged In Successfully"
        );
    }
}
