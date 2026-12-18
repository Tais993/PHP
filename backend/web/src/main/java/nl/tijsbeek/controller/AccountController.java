package nl.tijsbeek.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import nl.tijsbeek.dto.request.AuthRequest;
import nl.tijsbeek.entities.Account;
import nl.tijsbeek.entities.ExternalIdentity;
import nl.tijsbeek.entities.ExternalIdentityProvider;
import nl.tijsbeek.interfaces.services.AccountService;
import nl.tijsbeek.interfaces.services.ExternalAuthenticationService;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.util.Locale;
import java.util.Optional;

@RestController
@RequestMapping("/account")
public class AccountController {

    private final AccountService accounts;
    private final ExternalAuthenticationService identities;

    public AccountController(AccountService accounts, ExternalAuthenticationService identities) {
        this.accounts = accounts;
        this.identities = identities;
    }

    @GetMapping
    public ResponseEntity<ProfileResponse> get(@AuthenticationPrincipal Long accountId) {
        return profile(accounts.getAccount(accountId));
    }

    @PatchMapping
    public ResponseEntity<ProfileResponse> update(@AuthenticationPrincipal Long accountId,
                                                  @Valid @RequestBody EmailRequest request) {
        return profile(accounts.updateEmail(accountId, request.email()));
    }

    @DeleteMapping("/github")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unlink(@AuthenticationPrincipal Long accountId) {
        identities.unlink(accountId, ExternalIdentityProvider.GITHUB);
    }

    private ResponseEntity<ProfileResponse> profile(Account account) {
        Optional<ExternalIdentity> github = identities.findIdentity(account.getId(), ExternalIdentityProvider.GITHUB);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(
                new ProfileResponse(account.getEmail(), github.isPresent(), github.map(ExternalIdentity::login).orElse(null)));
    }

    public record EmailRequest(
            @Email(message = "Email must be a valid email address")
            @JsonDeserialize(using = AuthRequest.StringDeserializer.class) String email) {
        public EmailRequest {
            if (email != null) {
                email = email.strip().toLowerCase(Locale.ROOT);
            }
        }
    }

    public record ProfileResponse(String email, boolean githubConnected, String githubLogin) {}
}
