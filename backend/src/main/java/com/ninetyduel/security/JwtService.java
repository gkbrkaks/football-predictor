package com.ninetyduel.security;

import com.ninetyduel.config.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

@Service
public class JwtService {

    private final JwtProperties jwtProperties;

    public JwtService(JwtProperties jwtProperties) {
        this.jwtProperties = jwtProperties;
    }

    public String generateToken(UserDetails userDetails) {
        return Jwts.builder()
                .subject(userDetails.getUsername())
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + jwtProperties.getExpirationMs()))
                .signWith(getSigningKey())
                .compact();
    }

    private static final String SIGNUP_TYPE = "google_signup";
    private static final long SIGNUP_TTL_MS = 30 * 60 * 1000L;

    /**
     * Short-lived token handed to the app after a first Google sign-in, until the user picks a username and
     * accepts the terms. Its subject is not an e-mail, so it can never pass as a sign-in token.
     */
    public String generateGoogleSignupToken(String googleSub, String email, String name) {
        return Jwts.builder()
                .subject("google-signup:" + googleSub)
                .claim("typ", SIGNUP_TYPE)
                .claim("gsub", googleSub)
                .claim("email", email)
                .claim("name", name == null ? "" : name)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + SIGNUP_TTL_MS))
                .signWith(getSigningKey())
                .compact();
    }

    /** The Google identity in a sign-up token, or null when the token is invalid, expired or another kind. */
    public com.ninetyduel.service.auth.GoogleTokenVerifier.GoogleIdentity parseGoogleSignupToken(String token) {
        try {
            Claims claims = parseClaims(token);
            if (!SIGNUP_TYPE.equals(claims.get("typ", String.class))) return null;
            return new com.ninetyduel.service.auth.GoogleTokenVerifier.GoogleIdentity(
                    claims.get("gsub", String.class), claims.get("email", String.class), claims.get("name", String.class));
        } catch (RuntimeException ex) {
            return null;
        }
    }

    public String extractUsername(String token) {
        return parseClaims(token).getSubject();
    }

    public boolean isTokenValid(String token, UserDetails userDetails) {
        Claims claims = parseClaims(token);
        return claims.getSubject().equals(userDetails.getUsername())
                && !claims.getExpiration().before(new Date())
                && !issuedBeforeCutoff(claims, userDetails);
    }

    /** Tokens issued before the account's cut-off (password reset) are no longer accepted. */
    private boolean issuedBeforeCutoff(Claims claims, UserDetails userDetails) {
        if (!(userDetails instanceof AppUserDetails app) || app.getTokensValidAfter() == null) {
            return false;
        }
        Date issuedAt = claims.getIssuedAt();
        return issuedAt == null || issuedAt.toInstant().isBefore(app.getTokensValidAfter());
    }

    private Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    private SecretKey getSigningKey() {
        byte[] keyBytes = jwtProperties.getSecret().getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < 32) {
            keyBytes = Decoders.BASE64.decode(
                    java.util.Base64.getEncoder().encodeToString(keyBytes));
        }
        return Keys.hmacShaKeyFor(keyBytes.length >= 32 ? keyBytes : padKey(keyBytes));
    }

    private byte[] padKey(byte[] keyBytes) {
        byte[] padded = new byte[32];
        System.arraycopy(keyBytes, 0, padded, 0, Math.min(keyBytes.length, 32));
        return padded;
    }
}
