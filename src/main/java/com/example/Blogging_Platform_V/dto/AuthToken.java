package com.example.Blogging_Platform_V.dto;

import com.example.Blogging_Platform_V.enums.Role;

/** What /auth/login and the Google login return. The client sends the token as "Authorization: Bearer <token>". */
public record AuthToken(String token, String tokenType, long expiresInSeconds, String username, Role role) {
}
