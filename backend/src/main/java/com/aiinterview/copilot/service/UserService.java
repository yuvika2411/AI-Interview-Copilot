package com.aiinterview.copilot.service;

import com.aiinterview.copilot.dto.*;
import com.aiinterview.copilot.entity.User;
import com.aiinterview.copilot.repository.InterviewRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import com.aiinterview.copilot.repository.UserRepository;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final ResumeService resumeService;
    private final InterviewRepository interviewRepository;
    private final StudentPracticeService practice;
    private final org.springframework.data.mongodb.core.MongoTemplate mongo;

    public UserService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService,
                       AuthenticationManager authenticationManager,
                       ResumeService resumeService,
                       InterviewRepository interviewRepository, StudentPracticeService practice,
                       org.springframework.data.mongodb.core.MongoTemplate mongo) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.authenticationManager = authenticationManager;
        this.resumeService = resumeService;
        this.interviewRepository = interviewRepository;
        this.practice = practice;
        this.mongo = mongo;
    }

    public RegisterResponse register(RegisterRequest request){
        if (request.getPassword().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password exceeds 72 UTF-8 bytes");
        }
        User user= new User();
        user.setName(request.getName());
        user.setOnboardingComplete(false);
        user.setEmail(normalizeEmail(request.getEmail()));
        user.setPassword(passwordEncoder.encode(request.getPassword()));

        User savedUser;
        try {
            savedUser = userRepository.insert(user);
        } catch (DuplicateKeyException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already exists");
        }

        return new RegisterResponse(
                savedUser.getId(),
                savedUser.getName(),
                savedUser.getEmail(),
                "User Registered Successfully"
        );
    }

    public LoginResponse login(LoginRequest request) {

        String email = normalizeEmail(request.getEmail());
        try {
            authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(email, request.getPassword()));
        } catch (BadCredentialsException ex) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }
        User user = userRepository.findByEmail(email);
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }
        String token = jwtService.generateToken(user.getId());

        return new LoginResponse(
                token,
                "User Logged In Successfully", Boolean.FALSE.equals(user.getOnboardingComplete())
        );
    }

    public ProfileResponse getProfile(User user){
        var response = new ProfileResponse(user.getId(), user.getName(), user.getEmail(), user.getResumeUrl());
        response.setHeadline(user.getHeadline());
        response.setLocation(user.getLocation());
        response.setSummary(user.getSummary());
        response.setSkills(user.getSkills());
        response.setPhoto(user.getPhoto());
        response.setPasswordLogin(user.getGoogleSubject() == null);
        return response;
    }

    public ProfileResponse updateProfile(User user,UpdateProfileRequest request){
        var update = new org.springframework.data.mongodb.core.query.Update().set("name", request.getName().strip());
        if (request.getHeadline() != null) update.set("headline", request.getHeadline().strip());
        if (request.getLocation() != null) update.set("location", request.getLocation().strip());
        if (request.getSummary() != null) update.set("summary", request.getSummary().strip());
        if (request.getSkills() != null) {
            update.set("skills", request.getSkills().stream().map(String::strip).distinct().toList());
        }
        if (request.getPhoto() != null) update.set("photo", ProfilePhoto.validated(request.getPhoto()));
        var saved = mongo.findAndModify(owner(user), update,
                org.springframework.data.mongodb.core.FindAndModifyOptions.options().returnNew(true), User.class);
        if (saved == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found");
        return getProfile(saved);
    }

    public void deleteProfile(User user) throws IOException {
        resumeService.deleteResume(user);
        interviewRepository.deleteByUserId(user.getId());
        practice.delete(user);
        userRepository.deleteById(user.getId());
    }

    public void finishOnboarding(User user) {
        mongo.updateFirst(owner(user), new org.springframework.data.mongodb.core.query.Update()
                .set("onboardingComplete", true), User.class);
    }

    public void changePassword(User user, String current, String replacement) {
        if (user.getGoogleSubject() != null || current.getBytes(StandardCharsets.UTF_8).length > 72
                || !passwordEncoder.matches(current, user.getPassword())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Current password is incorrect");
        }
        if (replacement.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password exceeds 72 UTF-8 bytes");
        }
        var match = owner(user).addCriteria(org.springframework.data.mongodb.core.query.Criteria.where("password").is(user.getPassword()));
        var update = new org.springframework.data.mongodb.core.query.Update().set("password", passwordEncoder.encode(replacement));
        if (mongo.updateFirst(match, update, User.class).getModifiedCount() != 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Password changed. Sign in again");
        }
    }

    private org.springframework.data.mongodb.core.query.Query owner(User user) {
        return org.springframework.data.mongodb.core.query.Query.query(
                org.springframework.data.mongodb.core.query.Criteria.where("_id").is(user.getId()));
    }

    private String normalizeEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }


}
