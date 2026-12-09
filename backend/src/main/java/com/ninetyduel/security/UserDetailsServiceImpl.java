package com.ninetyduel.security;

import com.ninetyduel.entity.User;
import com.ninetyduel.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UserDetailsServiceImpl implements UserDetailsService {

    private final UserRepository userRepository;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        // exact match first (JWT subjects), then case-insensitive (login typed as "Ali@Gmail.com")
        User user = userRepository.findByEmail(username)
                .or(() -> username == null ? java.util.Optional.empty()
                        : userRepository.findFirstByEmailIgnoreCase(username.trim()))
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
        return new AppUserDetails(
                user.getEmail(),
                user.getPasswordHash(),
                List.of(new SimpleGrantedAuthority("ROLE_USER")),
                user.getTokensValidAfter(),
                user.getLanguage()
        );
    }
}
