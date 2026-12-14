package com.femora.backend.controller;

import com.femora.backend.emailverification.EmailVerificationService;
import com.femora.backend.entity.User;
import com.femora.backend.repository.UserRepository;
import com.femora.backend.security.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final EmailVerificationService emailVerificationService;

    public AuthController(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            EmailVerificationService emailVerificationService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.emailVerificationService = emailVerificationService;
    }

    public record RegisterRequest(String email, String password, String name) {}
    public record LoginRequest(String email, String password) {}

    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody RegisterRequest request) {
        if (request.email() == null || request.email().isBlank() ||
                request.password() == null || request.password().isBlank() ||
                request.name() == null || request.name().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Name, email and password are required"));
        }
        User user = new User(request.email(), request.password(), request.name());

        String email = user.getEmail() == null ? "" : user.getEmail().trim().toLowerCase();
        user.setEmail(email);

        if (userRepository.existsByEmail(email)) {
            return ResponseEntity
                    .status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "Email already exists"));
        }

        // Blocks the account unless this email passed the OTP step (throws 403 otherwise).
        emailVerificationService.consumeVerification(email);

        user.setPassword(passwordEncoder.encode(user.getPassword()));
        User savedUser = userRepository.save(user);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(Map.of(
                        "message", "Registration successful",
                        "userId", savedUser.getId()
                ));
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest loginUser) {

        String rawEmail = loginUser.email() == null ? "" : loginUser.email().trim();

        // New accounts are stored in lowercase; older ones may not be, so try both.
        User existingUser = userRepository.findByEmail(rawEmail)
                .or(() -> userRepository.findByEmail(rawEmail.toLowerCase()))
                .orElse(null);

        if (existingUser == null || loginUser.password() == null ||
                !passwordEncoder.matches(
                        loginUser.password(),
                        existingUser.getPassword()
                )) {

            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("message", "Invalid email or password"));
        }

        return ResponseEntity.ok(
                Map.of(
                        "message", "Login successful",
                        "userId", existingUser.getId(),
                        "name", existingUser.getName() == null ? "" : existingUser.getName(),
                        "role", existingUser.getRole().name(),
                        "official", existingUser.isOfficial(),
                        "email", existingUser.getEmail(),
                        // signed login token: the frontend sends it with every request
                        "token", jwtService.issue(existingUser.getId())
                )
        );
    }
}