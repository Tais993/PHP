package nl.tijsbeek.controller;

import jakarta.validation.Valid;
import nl.tijsbeek.config.BearerAuthentication;
import nl.tijsbeek.dto.request.AuthRequest;
import nl.tijsbeek.dto.response.AuthResponse;
import nl.tijsbeek.interfaces.services.AccountService;
import nl.tijsbeek.interfaces.services.AuthenticationService;
import nl.tijsbeek.results.AuthenticationResult;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthenticationService authenticationService;
    private final AccountService accountService;
    private final BearerAuthentication authentication;

    public AuthController(AuthenticationService authenticationService, AccountService accountService,
                          BearerAuthentication authentication) {
        this.authenticationService = authenticationService;
        this.accountService = accountService;
        this.authentication = authentication;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody AuthRequest request) {
        AuthenticationResult result = authenticationService.register(request.email(), request.password());
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(AuthResponse.fromDomain(result));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody AuthRequest request) {
        AuthenticationResult result = authenticationService.login(request.email(), request.password());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(AuthResponse.fromDomain(result));
    }

    @DeleteMapping("/account")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAccount(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        accountService.deleteAccount(authentication.requireAccountId(authorization));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleInvalidRequest(MethodArgumentNotValidException exception) {
        FieldError error = exception.getBindingResult().getFieldError("email");
        if (error == null) {
            return exception.getBody();
        }
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, error.getDefaultMessage());
        problem.setProperty("field", error.getField());
        return problem;
    }
}
