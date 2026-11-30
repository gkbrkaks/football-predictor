package com.ninetyduel.controller;

import com.ninetyduel.dto.response.MatchOddsResponse;
import com.ninetyduel.dto.response.MatchResponse;
import com.ninetyduel.entity.User;
import com.ninetyduel.enums.MatchStatus;
import com.ninetyduel.exception.ApiException;
import com.ninetyduel.repository.UserRepository;
import com.ninetyduel.service.MatchOddsService;
import com.ninetyduel.service.MatchService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/matches")
@RequiredArgsConstructor
public class MatchController {

    private final MatchService matchService;
    private final MatchOddsService matchOddsService;
    private final UserRepository userRepository;

    @GetMapping
    public List<MatchResponse> list(
            @RequestParam(required = false) MatchStatus status,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        User user = resolveUser(userDetails);
        return matchService.listMatches(status, user);
    }

    @GetMapping("/{id}/odds")
    public MatchOddsResponse getOdds(@PathVariable Long id) {
        return matchOddsService.getMatchOdds(id);
    }

    @GetMapping("/{id}")
    public MatchResponse get(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        User user = resolveUser(userDetails);
        return matchService.getMatch(id, user);
    }

    private User resolveUser(UserDetails userDetails) {
        if (userDetails == null) {
            return guestUser();
        }
        return userRepository.findByEmail(userDetails.getUsername())
                .orElseThrow(() -> new ApiException("User not found", HttpStatus.NOT_FOUND));
    }

    private User guestUser() {
        return User.builder().id(-1L).username("guest").email("guest@guest.com").build();
    }
}
