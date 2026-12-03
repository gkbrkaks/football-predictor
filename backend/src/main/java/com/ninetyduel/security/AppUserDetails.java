package com.ninetyduel.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.User;

import java.time.Instant;
import java.util.Collection;

/** Spring's user plus the moment before which this account's tokens are no longer accepted. */
public class AppUserDetails extends User {

    private final Instant tokensValidAfter;

    public AppUserDetails(String username, String password, Collection<? extends GrantedAuthority> authorities,
                          Instant tokensValidAfter) {
        super(username, password, authorities);
        this.tokensValidAfter = tokensValidAfter;
    }

    public Instant getTokensValidAfter() {
        return tokensValidAfter;
    }
}
