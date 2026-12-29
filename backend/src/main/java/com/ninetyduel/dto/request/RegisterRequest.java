package com.ninetyduel.dto.request;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RegisterRequest {
    @NotBlank @Size(min = 3, max = 50)
    private String username;
    @NotBlank @Email
    private String email;
    @NotBlank @Size(min = 6)
    private String password;
    /** User confirmed being 18 or older (the game simulates betting, so it is 18+). */
    @AssertTrue(message = "18 yaşından büyük olduğunu onaylamalısın")
    private boolean ageConfirmed;
    /**
     * User accepted the Terms of Use and Privacy Policy. Sent by app versions whose sign-up checkbox
     * links to them; older versions leave it out, so their accounts get no acceptance date.
     */
    private boolean termsAccepted;
}
