package nl.tijsbeek.errors;

import nl.tijsbeek.exceptions.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.net.URI;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler({
            TaskNotFoundException.class,
            BoardNotFoundException.class,
            BoardStatusNotFoundException.class,
            BoardMembershipNotFoundException.class,
            BoardViewNotFoundException.class
    })
    public ProblemDetail handleNotFound(RuntimeException exception) {
        return createProblem(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler({InvalidTaskReferenceException.class, InvalidFilterRulesException.class, InvalidOrderException.class})
    public ProblemDetail handleBadRequest(RuntimeException exception) {
        return createProblem(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    @ExceptionHandler(DomainValidationException.class)
    public ProblemDetail handleDomainValidation(DomainValidationException exception) {
        ProblemDetail problem = createProblem(HttpStatus.BAD_REQUEST, exception.getMessage());
        problem.setProperty("field", exception.getField());
        return problem;
    }

    @ExceptionHandler(BoardAccessDeniedException.class)
    public ProblemDetail handleForbidden(BoardAccessDeniedException exception) {
        return createProblem(HttpStatus.FORBIDDEN, exception.getMessage());
    }

    @ExceptionHandler({DuplicateAccountEmailException.class, AccountOwnsBoardsException.class,
            BoardMembershipConflictException.class})
    public ProblemDetail handleConflict(RuntimeException exception) {
        return createProblem(HttpStatus.CONFLICT, exception.getMessage());
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ProblemDetail handleInvalidCredentials(InvalidCredentialsException exception) {
        return createProblem(HttpStatus.UNAUTHORIZED, exception.getMessage());
    }

    @ExceptionHandler(TokenIssuanceUnavailableException.class)
    public ProblemDetail handleTokenIssuanceUnavailable(TokenIssuanceUnavailableException exception) {
        return createProblem(HttpStatus.SERVICE_UNAVAILABLE, exception.getMessage());
    }

    private ProblemDetail createProblem(HttpStatus status, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create("about:blank"));
        return problem;
    }
}
