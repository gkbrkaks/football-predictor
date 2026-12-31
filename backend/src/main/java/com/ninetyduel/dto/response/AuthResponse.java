package com.ninetyduel.dto.response;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class AuthResponse {
    private String token;
    private UserResponse user;
    /** Google sign-in for a new e-mail: the app asks for a username and the terms, then calls /google/complete. */
    private boolean needsProfile;
    private String signupToken;
    private String suggestedUsername;
    private String email;
}
