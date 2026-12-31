package com.ninetyduel.service.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import com.ninetyduel.dto.request.GoogleCompleteRequest;
import com.ninetyduel.dto.request.RegisterRequest;
import com.ninetyduel.exception.ApiException;
import com.ninetyduel.repository.LeagueMemberRepository;
import com.ninetyduel.repository.UserRepository;
import com.ninetyduel.security.JwtService;
import com.ninetyduel.service.AuthService;
import com.ninetyduel.service.ProfileService;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = "football.sync.enabled=false")
@ActiveProfiles("test")
@Transactional
class GoogleSignInIntegrationTest {

    @MockBean GoogleTokenVerifier verifier;
    @Autowired AuthService authService;
    @Autowired ProfileService profileService;
    @Autowired UserRepository userRepository;
    @Autowired LeagueMemberRepository leagueMemberRepository;
    @Autowired JwtService jwtService;

    private GoogleTokenVerifier.GoogleIdentity google(String email, String name) {
        var id = new GoogleTokenVerifier.GoogleIdentity("g-" + UUID.randomUUID(), email, name);
        when(verifier.verify(anyString())).thenReturn(id);
        return id;
    }

    private static String unique() {
        return UUID.randomUUID().toString().substring(0, 6);
    }

    @Test
    void newGoogleUserPicksUsernameThenJoinsTheGlobalLeague() {
        String s = unique();
        var id = google("ayse" + s + "@gmail.com", "Ayşe Yılmaz");

        var first = authService.googleSignIn("token");
        assertThat(first.isNeedsProfile()).isTrue();
        assertThat(first.getToken()).isNull();
        assertThat(first.getSuggestedUsername()).startsWith("ayse");
        assertThat(userRepository.findByEmail(id.email())).isEmpty();

        var done = authService.completeGoogleSignUp(
                new GoogleCompleteRequest(first.getSignupToken(), "ayse_" + s, true, true));
        assertThat(done.getToken()).isNotBlank();
        var user = userRepository.findByEmail(id.email()).orElseThrow();
        assertThat(user.getAuthProvider()).isEqualTo("GOOGLE");
        assertThat(user.getGoogleSub()).isEqualTo(id.sub());
        assertThat(user.getTermsAcceptedAt()).isNotNull();
        assertThat(leagueMemberRepository.findAll().stream().anyMatch(m -> m.getUser().getId().equals(user.getId()))).isTrue();

        // second time: straight in
        var again = authService.googleSignIn("token");
        assertThat(again.isNeedsProfile()).isFalse();
        assertThat(again.getToken()).isNotBlank();
    }

    @Test
    void existingEmailAccountIsLinkedInsteadOfDuplicated() {
        String s = unique();
        RegisterRequest r = new RegisterRequest();
        r.setUsername("mail" + s);
        r.setEmail("mail" + s + "@gmail.com");
        r.setPassword("secret123");
        r.setAgeConfirmed(true);
        r.setTermsAccepted(true);
        authService.register(r);
        var id = google("mail" + s + "@gmail.com", "Mail User");

        var res = authService.googleSignIn("token");
        assertThat(res.isNeedsProfile()).isFalse();
        assertThat(res.getUser().getUsername()).isEqualTo("mail" + s);
        var user = userRepository.findByEmail(id.email()).orElseThrow();
        assertThat(user.getGoogleSub()).isEqualTo(id.sub());
        assertThat(user.getAuthProvider()).isEqualTo("EMAIL");
    }

    @Test
    void signupTokenCannotBeForgedOrReplacedByAnAccessToken() {
        assertThatThrownBy(() -> authService.completeGoogleSignUp(
                new GoogleCompleteRequest("not-a-token", "someone", true, true)))
                .isInstanceOf(ApiException.class);
        String access = jwtService.generateToken(new org.springframework.security.core.userdetails.User(
                "x@test.dev", "p", java.util.List.of()));
        assertThat(jwtService.parseGoogleSignupToken(access)).isNull();
        String signup = jwtService.generateGoogleSignupToken("sub1", "a@b.c", "A");
        assertThat(jwtService.extractUsername(signup)).doesNotContain("@");
    }

    @Test
    void takenOrInvalidUsernameIsRefused() {
        String s = unique();
        google("taken" + s + "@gmail.com", "Taken");
        var first = authService.googleSignIn("token");
        var other = new RegisterRequest();
        other.setUsername("busy" + s);
        other.setEmail("busy" + s + "@test.dev");
        other.setPassword("secret123");
        other.setAgeConfirmed(true);
        authService.register(other);

        assertThatThrownBy(() -> authService.completeGoogleSignUp(
                new GoogleCompleteRequest(first.getSignupToken(), "BUSY" + s, true, true)))
                .isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> authService.completeGoogleSignUp(
                new GoogleCompleteRequest(first.getSignupToken(), "a b", true, true)))
                .isInstanceOf(ApiException.class);
        assertThat(authService.usernameAvailability("busy" + s)).containsEntry("available", false);
        assertThat(authService.usernameAvailability("free_" + s)).containsEntry("available", true);
    }

    @Test
    void usernameCanChangeOnceEvery30Days() {
        String s = unique();
        RegisterRequest r = new RegisterRequest();
        r.setUsername("old" + s);
        r.setEmail("old" + s + "@test.dev");
        r.setPassword("secret123");
        r.setAgeConfirmed(true);
        authService.register(r);
        var user = userRepository.findByEmail("old" + s + "@test.dev").orElseThrow();

        var p = profileService.changeUsername(user, "new" + s);
        assertThat(p.getUsername()).isEqualTo("new" + s);
        assertThat(p.getDisplayName()).isEqualTo("new" + s);
        assertThat(p.getUsernameChangeAvailableAt()).isAfter(Instant.now().plus(29, ChronoUnit.DAYS));
        assertThatThrownBy(() -> profileService.changeUsername(user, "again" + s)).isInstanceOf(ApiException.class);

        var fresh = userRepository.findById(user.getId()).orElseThrow();
        fresh.setUsernameChangedAt(Instant.now().minus(31, ChronoUnit.DAYS));
        userRepository.save(fresh);
        assertThat(profileService.changeUsername(user, "again" + s).getUsername()).isEqualTo("again" + s);
    }

    @Test
    void suggestionsAreCleanAndFree() {
        assertThat(UsernamePolicy.slug("Gökberk Aksakallı")).isEqualTo("gokberkaksakalli");
        assertThat(UsernamePolicy.slug("José Ñúñez")).isEqualTo("josenunez");
    }
}
