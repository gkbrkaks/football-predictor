package com.ninetyduel.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.User;

import java.time.Instant;
import java.util.Collection;

/** Spring's user plus the moment before which this account's tokens are no longer accepted. */
public class AppUserDetails extends User {

    private final Instant tokensValidAfter;
    private final String language;

    public AppUserDetails(String username, String password, Collection<? extends GrantedAuthority> authorities,
                          Instant tokensValidAfter, String language) {
        super(username, password, authorities);
        this.tokensValidAfter = tokensValidAfter;
        this.language = language;
    }

    public String getLanguage() {
        return language;
    }

    public Instant getTokensValidAfter() {
        return tokensValidAfter;
    }
}
