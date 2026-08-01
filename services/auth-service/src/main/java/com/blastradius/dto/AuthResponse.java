package com.blastradius.dto;

public class AuthResponse {
    private String token;
    private String username;
    private String role;
    private Long orgId;
    private String message;

    public AuthResponse() {}

    public AuthResponse(String token, String username, String role, Long orgId) {
        this.token = token;
        this.username = username;
        this.role = role;
        this.orgId = orgId;
        this.message = "Authentication successful";
    }

    public AuthResponse(String message) {
        this.message = message;
    }

    public String getToken() { return token; }
    public String getUsername() { return username; }
    public String getRole() { return role; }
    public Long getOrgId() { return orgId; }
    public String getMessage() { return message; }
}