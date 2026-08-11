package com.aiinterview.copilot.service;

import com.aiinterview.copilot.dto.*;
import com.aiinterview.copilot.entity.User;
import com.aiinterview.copilot.exception.InvalidCredentialsException;
import com.aiinterview.copilot.repository.UserRepository;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;

    public UserService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService,
                       AuthenticationManager authenticationManager) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.authenticationManager = authenticationManager;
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

    public LoginResponse login(LoginRequest request) {

        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        request.getEmail(),
                        request.getPassword()
                )
        );

        User user = userRepository.findByEmail(request.getEmail());

        String token = jwtService.generateToken(user.getEmail());

        return new LoginResponse(
                token,
                "User Logged In Successfully"
        );
    }

    public ProfileResponse getProfile(User user){
        return new ProfileResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getResumeUrl()
        );
    }

    public ProfileResponse updateProfile(User user,UpdateProfileRequest request){
            user.setName(request.getName());
            User updatedUser= userRepository.save(user);

            return new ProfileResponse(
                    updatedUser.getId(),
                    updatedUser.getName(),
                    updatedUser.getEmail(),
                    updatedUser.getResumeUrl()
            );
    }

    public void deleteProfile(User user){
        userRepository.deleteById(user.getId());
    }


}
