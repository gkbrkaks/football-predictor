package com.ninetyduel.service;

import com.ninetyduel.dto.request.GoogleCompleteRequest;
import com.ninetyduel.service.auth.GoogleTokenVerifier;
import com.ninetyduel.service.auth.UsernamePolicy;

import com.ninetyduel.dto.request.LoginRequest;
import com.ninetyduel.dto.request.RegisterRequest;
import com.ninetyduel.dto.response.AuthResponse;
import com.ninetyduel.dto.response.UserResponse;
import com.ninetyduel.entity.League;
import com.ninetyduel.entity.LeagueMember;
import com.ninetyduel.entity.User;
import com.ninetyduel.entity.UserScore;
import com.ninetyduel.entity.UserStats;
import com.ninetyduel.enums.LeagueMemberRole;
import com.ninetyduel.enums.PeriodType;
import com.ninetyduel.exception.ApiException;
import com.ninetyduel.repository.LeagueMemberRepository;
import com.ninetyduel.repository.UserRepository;
import com.ninetyduel.repository.UserScoreRepository;
import com.ninetyduel.repository.UserStatsRepository;
import com.ninetyduel.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final GlobalLeagueService globalLeagueService;
    private final LeagueMemberRepository leagueMemberRepository;
    private final UserScoreRepository userScoreRepository;
    private final UserStatsRepository userStatsRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final GamificationService gamificationService;
    private final CreditWalletService creditWalletService;
    private final PublicUserCodeService publicUserCodeService;
    private final GoogleTokenVerifier googleTokenVerifier;
    private final UsernamePolicy usernamePolicy;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        // e-mails are case-insensitive: store them lower-case and refuse "Ali@x" when "ali@x" exists
        request.setEmail(request.getEmail().trim().toLowerCase(java.util.Locale.ROOT));
        request.setUsername(request.getUsername().trim());
        if (userRepository.existsByEmailIgnoreCase(request.getEmail())) {
            throw new ApiException("Email already in use", HttpStatus.CONFLICT);
        }
        if (userRepository.existsByUsernameIgnoreCase(request.getUsername())) {
            throw new ApiException("Username already in use", HttpStatus.CONFLICT);
        }

        User user = createUser(request.getUsername(), request.getEmail(),
                passwordEncoder.encode(request.getPassword()), "EMAIL", null, request.isTermsAccepted());
        return signedIn(user);
    }

    /**
     * "Google ile devam et". An account with this Google id or e-mail signs straight in (an e-mail account is
     * linked to Google). A new e-mail gets a sign-up token; the app then asks for a username and the terms.
     */
    @Transactional
    public AuthResponse googleSignIn(String idToken) {
        GoogleTokenVerifier.GoogleIdentity google = googleTokenVerifier.verify(idToken);
        java.util.Optional<User> existing = findGoogleUser(google);
        if (existing.isPresent()) {
            return signedIn(linkGoogle(existing.get(), google));
        }
        return AuthResponse.builder()
                .needsProfile(true)
                .signupToken(jwtService.generateGoogleSignupToken(google.sub(), google.email(), google.name()))
                .suggestedUsername(usernamePolicy.suggest(google.name(), google.email()))
                .email(google.email())
                .build();
    }

    @Transactional
    public AuthResponse completeGoogleSignUp(GoogleCompleteRequest request) {
        GoogleTokenVerifier.GoogleIdentity google = jwtService.parseGoogleSignupToken(request.signupToken());
        if (google == null) {
            throw new ApiException("Kayıt süresi doldu. Google ile tekrar devam et.", HttpStatus.UNAUTHORIZED);
        }
        java.util.Optional<User> existing = findGoogleUser(google);
        if (existing.isPresent()) {
            return signedIn(linkGoogle(existing.get(), google));
        }
        String username = usernamePolicy.requireValidAndFree(request.username());
        // Google accounts have no password; "Şifremi unuttum" can set one later.
        String unusablePassword = passwordEncoder.encode(java.util.UUID.randomUUID() + "-" + java.util.UUID.randomUUID());
        User user = createUser(username, google.email(), unusablePassword, "GOOGLE", google.sub(), true);
        return signedIn(user);
    }

    public java.util.Map<String, Object> usernameAvailability(String username) {
        String trimmed = username == null ? "" : username.trim();
        boolean valid = UsernamePolicy.isValid(trimmed);
        return java.util.Map.of("valid", valid, "available", valid && usernamePolicy.isFree(trimmed));
    }

    private java.util.Optional<User> findGoogleUser(GoogleTokenVerifier.GoogleIdentity google) {
        return userRepository.findByGoogleSub(google.sub())
                .or(() -> userRepository.findByEmail(google.email()));
    }

    private User linkGoogle(User user, GoogleTokenVerifier.GoogleIdentity google) {
        if (user.getGoogleSub() == null) {
            user.setGoogleSub(google.sub());
            user = userRepository.save(user);
        }
        return user;
    }

    private AuthResponse signedIn(User user) {
        String token = jwtService.generateToken(
                new org.springframework.security.core.userdetails.User(user.getEmail(), user.getPasswordHash(),
                        java.util.List.of()));
        return AuthResponse.builder()
                .token(token)
                .user(toUserResponse(user))
                .build();
    }

    private User createUser(String username, String email, String passwordHash, String provider, String googleSub,
                            boolean termsAccepted) {
        League league = globalLeagueService.getGlobalLeague();

        User user = User.builder()
                .username(username)
                .email(email)
                .passwordHash(passwordHash)
                .authProvider(provider)
                .googleSub(googleSub)
                .league(league)
                .publicUserCode(publicUserCodeService.generateUniqueCode())
                .displayName(username)
                .language(com.ninetyduel.i18n.Languages.currentRequest())
                .searchableByCode(true)
                .credits(CreditService.DEFAULT_MAX_CREDITS)
                .maxCredits(CreditService.DEFAULT_MAX_CREDITS)
                .creditsRefreshedAt(java.time.Instant.now())
                .ageConfirmedAt(java.time.Instant.now())
                .termsAcceptedAt(termsAccepted ? java.time.Instant.now() : null)
                .build();
        user = userRepository.save(user);

        userStatsRepository.save(UserStats.builder().user(user).build());

        leagueMemberRepository.save(LeagueMember.builder()
                .league(league)
                .user(user)
                .role(LeagueMemberRole.MEMBER)
                .build());

        creditWalletService.ensureGlobalWallet(user);

        userScoreRepository.save(UserScore.builder()
                .user(user)
                .league(league)
                .periodType(PeriodType.ALL_TIME)
                .periodKey("")
                .totalPoints(0)
                .build());

        gamificationService.onUserRegistered(user);
        return user;
    }

    public AuthResponse login(LoginRequest request) {
        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getEmail(), request.getPassword()));

        User user = userRepository.findByEmail(auth.getName())
                .orElseThrow(() -> new ApiException("User not found", HttpStatus.NOT_FOUND));

        String token = jwtService.generateToken(
                (org.springframework.security.core.userdetails.User) auth.getPrincipal());

        return AuthResponse.builder()
                .token(token)
                .user(toUserResponse(user))
                .build();
    }

    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ApiException("User not found", HttpStatus.NOT_FOUND));
        return toUserResponse(user);
    }

    private UserResponse toUserResponse(User user) {
        int totalPoints = userScoreRepository.findByUserId(user.getId())
                .map(UserScore::getTotalPoints)
                .orElse(0);
        Integer rank = userScoreRepository.findByUserId(user.getId())
                .map(userScoreRepository::liveRank)
                .orElse(null);

        return UserResponse.builder()
                .id(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .totalPoints(totalPoints)
                .rank(rank)
                .xp(user.getXp())
                .level(user.getLevel())
                .disclaimerAccepted(user.getDisclaimerAcceptedAt() != null)
                .build();
    }
}
