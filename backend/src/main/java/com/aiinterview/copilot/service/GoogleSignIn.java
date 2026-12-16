package com.aiinterview.copilot.service;

import com.aiinterview.copilot.entity.User;
import com.aiinterview.copilot.repository.UserRepository;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class GoogleSignIn {
    private final GoogleIdTokenVerifier verifier;
    private final UserRepository users;
    private final JwtService jwt;
    private final PasswordEncoder passwords;

    public GoogleSignIn(@Value("${GOOGLE_CLIENT_ID:}") String clientId, UserRepository users,
                        JwtService jwt, PasswordEncoder passwords) {
        this.users = users;
        this.jwt = jwt;
        this.passwords = passwords;
        this.verifier = clientId.isBlank() ? null : new GoogleIdTokenVerifier.Builder(
                new NetHttpTransport(), GsonFactory.getDefaultInstance())
                .setAudience(List.of(clientId.strip())).build();
    }

    public Result login(Request request) {
        if (verifier == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Google sign-in is unavailable");
        }
        com.google.api.client.googleapis.auth.oauth2.GoogleIdToken token;
        try {
            token = verifier.verify(request.credential());
        } catch (IOException | GeneralSecurityException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Google sign-in is unavailable");
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid Google credential");
        }
        if (token == null || !Boolean.TRUE.equals(token.getPayload().getEmailVerified())
                || token.getPayload().getEmail() == null || token.getPayload().getSubject() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid Google credential");
        }

        var claims = token.getPayload();
        var existing = users.findByGoogleSubject(claims.getSubject());
        if (existing != null) return result(existing);

        User candidate = new User();
        candidate.setOnboardingComplete(false);
        candidate.setGoogleSubject(claims.getSubject());
        candidate.setEmail(claims.getEmail().strip().toLowerCase(Locale.ROOT));
        var name = claims.get("name");
        String displayName = name instanceof String value && !value.isBlank() ? value.strip() : candidate.getEmail();
        candidate.setName(displayName.substring(0, Math.min(100, displayName.length())));
        candidate.setPassword(passwords.encode(UUID.randomUUID().toString()));
        try {
            return result(users.insert(candidate));
        } catch (DuplicateKeyException ex) {
            existing = users.findByGoogleSubject(claims.getSubject());
            if (existing != null) return result(existing);
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Sign in using your existing email and password");
        }
    }

    private Result result(User user) {
        return new Result(jwt.generateToken(user.getId()), user.getEmail(), Boolean.FALSE.equals(user.getOnboardingComplete()));
    }

    public record Request(@NotBlank @Size(max = 8192) String credential) {}
    public record Result(String token, String email, boolean needsOnboarding) {}
}
