package com.ninetyduel.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
@RequiredArgsConstructor
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final UserDetailsService userDetailsService;
    private final com.ninetyduel.repository.UserRepository userRepository;
    private final LastSeenTracker lastSeenTracker;

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {
        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = authHeader.substring(7);

        try {
            String username = jwtService.extractUsername(token);

            if (username != null && SecurityContextHolder.getContext().getAuthentication() == null) {
                UserDetails userDetails = userDetailsService.loadUserByUsername(username);
                if (jwtService.isTokenValid(token, userDetails)) {
                    UsernamePasswordAuthenticationToken authToken =
                            new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
                    authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(authToken);
                    rememberLanguage(request, userDetails);
                    lastSeenTracker.touch(userDetails.getUsername(), request.getHeader("User-Agent"));
                }
            }
        } catch (UsernameNotFoundException | io.jsonwebtoken.JwtException ex) {
            // Geçersiz veya eski token (ör. DB sıfırlandıktan sonra)
            SecurityContextHolder.clearContext();
        }

        filterChain.doFilter(request, response);
    }

    /** Keeps the user's app language up to date so notifications and e-mails are written in it. */
    private void rememberLanguage(HttpServletRequest request, UserDetails userDetails) {
        String language = com.ninetyduel.i18n.Languages.fromRequest(request);
        if (language == null || !(userDetails instanceof AppUserDetails details)
                || language.equals(details.getLanguage())) {
            return;
        }
        try {
            userRepository.updateLanguage(details.getUsername(), language);
        } catch (RuntimeException ex) {
            logger.warn("Could not save the app language", ex);
        }
    }
}
