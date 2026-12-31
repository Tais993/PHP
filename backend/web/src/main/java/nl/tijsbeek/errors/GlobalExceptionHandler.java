package nl.tijsbeek.errors;

import nl.tijsbeek.exceptions.*;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.net.URI;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {
    private static final String FIELD_PROPERTY = "field";

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException exception,
                                                                  HttpHeaders headers, HttpStatusCode status,
                                                                  WebRequest request) {
        var error = exception.getBindingResult().getFieldError("email");
        if (error == null) {
            return super.handleMethodArgumentNotValid(exception, headers, status, request);
        }

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, error.getDefaultMessage());
        problem.setProperty(FIELD_PROPERTY, error.getField());
        return handleExceptionInternal(exception, problem, headers, status, request);
    }

    @ExceptionHandler({
            AccountNotFoundException.class,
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
        problem.setProperty(FIELD_PROPERTY, exception.getField());
        return problem;
    }

    @ExceptionHandler(BoardAccessDeniedException.class)
    public ProblemDetail handleForbidden(BoardAccessDeniedException exception) {
        return createProblem(HttpStatus.FORBIDDEN, exception.getMessage());
    }

    @ExceptionHandler(DuplicateAccountNameException.class)
    public ProblemDetail handleDuplicateName(DuplicateAccountNameException exception) {
        ProblemDetail problem = createProblem(HttpStatus.CONFLICT, exception.getMessage());
        problem.setProperty(FIELD_PROPERTY, "name");
        return problem;
    }

    @ExceptionHandler(DuplicateAccountEmailException.class)
    public ProblemDetail handleDuplicateEmail(DuplicateAccountEmailException exception) {
        ProblemDetail problem = createProblem(HttpStatus.CONFLICT, exception.getMessage());
        problem.setProperty(FIELD_PROPERTY, "email");
        return problem;
    }

    @ExceptionHandler({AccountOwnsBoardsException.class,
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
