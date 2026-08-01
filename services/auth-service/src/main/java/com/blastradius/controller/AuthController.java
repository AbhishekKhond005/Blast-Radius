package com.blastradius.controller;

import com.blastradius.dto.AuthRequest;
import com.blastradius.dto.AuthResponse;
import com.blastradius.dto.RegisterRequest;
import com.blastradius.model.Organization;
import com.blastradius.model.User;
import com.blastradius.repository.OrganizationRepository;
import com.blastradius.repository.UserRepository;
import com.blastradius.security.JwtUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtils jwtUtils;
    private final OrganizationRepository orgRepository;

    public AuthController(UserRepository userRepository,
                          PasswordEncoder passwordEncoder,
                          JwtUtils jwtUtils,
                          OrganizationRepository orgRepository) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtils = jwtUtils;
        this.orgRepository = orgRepository;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@RequestBody RegisterRequest request) {
        if (userRepository.existsByUsername(request.getUsername())) {
            return ResponseEntity.badRequest()
                    .body(new AuthResponse("Username already taken"));
        }
        if (userRepository.existsByEmail(request.getEmail())) {
            return ResponseEntity.badRequest()
                    .body(new AuthResponse("Email already registered"));
        }

        User user = new User(
                request.getUsername(),
                passwordEncoder.encode(request.getPassword()),
                request.getEmail(),
                request.getRole() != null ? request.getRole() : "USER"
        );

        // Handle org registration
        if (request.getOrgName() != null && !request.getOrgName().isBlank()) {
            Optional<Organization> existingOrg = orgRepository.findByName(request.getOrgName());
            Organization org = existingOrg.orElseGet(() -> {
                Organization newOrg = new Organization(
                        request.getOrgName(),
                        "Organization for " + request.getOrgName(),
                        request.getEmail()
                );
                return orgRepository.save(newOrg);
            });
            user.setOrgId(org.getId());
            if (existingOrg.isEmpty()) {
                // First user in org gets ADMIN role
                user.setRole("ADMIN");
            }
        }

        userRepository.save(user);

        String token = jwtUtils.generateToken(user.getUsername(), user.getRole(), user.getOrgId());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new AuthResponse(token, user.getUsername(), user.getRole(), user.getOrgId()));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@RequestBody AuthRequest request) {
        var userOpt = userRepository.findByUsername(request.getUsername());

        if (userOpt.isEmpty() || !passwordEncoder.matches(request.getPassword(), userOpt.get().getPassword())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new AuthResponse("Invalid username or password"));
        }

        User user = userOpt.get();
        String token = jwtUtils.generateToken(user.getUsername(), user.getRole(), user.getOrgId());
        return ResponseEntity.ok(new AuthResponse(token, user.getUsername(), user.getRole(), user.getOrgId()));
    }

    @GetMapping("/validate")
    public ResponseEntity<AuthResponse> validate(@RequestHeader("Authorization") String bearer) {
        if (bearer == null || !bearer.startsWith("Bearer ")) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new AuthResponse("Missing or invalid token"));
        }
        String token = bearer.substring(7);
        if (jwtUtils.validateToken(token)) {
            String username = jwtUtils.getUsernameFromToken(token);
            String role = jwtUtils.getRoleFromToken(token);
            Long orgId = jwtUtils.getOrgIdFromToken(token);
            return ResponseEntity.ok(new AuthResponse(token, username, role, orgId));
        }
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(new AuthResponse("Invalid or expired token"));
    }

    // ========== Organization Endpoints ==========

    @GetMapping("/orgs")
    public ResponseEntity<List<Organization>> getAllOrgs() {
        return ResponseEntity.ok(orgRepository.findAll());
    }

    @GetMapping("/orgs/{id}")
    public ResponseEntity<Organization> getOrg(@PathVariable Long id) {
        return orgRepository.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/orgs")
    public ResponseEntity<Organization> createOrg(@RequestBody Organization org) {
        if (orgRepository.findByName(org.getName()).isPresent()) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(orgRepository.save(org));
    }

    @GetMapping("/users/me")
    public ResponseEntity<?> getCurrentUser(@RequestHeader("Authorization") String bearer) {
        if (bearer == null || !bearer.startsWith("Bearer ")) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        String token = bearer.substring(7);
        if (!jwtUtils.validateToken(token)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        String username = jwtUtils.getUsernameFromToken(token);
        return userRepository.findByUsername(username)
                .map(user -> ResponseEntity.ok(new AuthResponse(
                        token,
                        user.getUsername(),
                        user.getRole(),
                        user.getOrgId())))
                .orElse(ResponseEntity.notFound().build());
    }
}