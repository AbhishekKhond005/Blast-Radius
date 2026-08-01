package com.blastradius.dto;

public class RegisterRequest {
    private String username;
    private String password;
    private String email;
    private String role = "USER";
    private String orgName;  // optional: create/join org on registration

    public RegisterRequest() {}

    public String getUsername() { return username; }
    public String getPassword() { return password; }
    public String getEmail() { return email; }
    public String getRole() { return role; }
    public String getOrgName() { return orgName; }
}