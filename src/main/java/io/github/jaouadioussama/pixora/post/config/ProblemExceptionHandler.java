package io.github.jaouadioussama.pixora.post.config;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * The one global exception handler (conventions.md section 4.5): an error is an RFC 9457 {@code
 * application/problem+json} with a stable {@code code}. So far it answers the refusals of the
 * security filter chain.
 */
@RestControllerAdvice
class ProblemExceptionHandler {

  private static final String UNAUTHENTICATED_DETAIL =
      "Authentication is required to access this resource.";
  private static final String FORBIDDEN_DETAIL = "You are not allowed to access this resource.";

  @ExceptionHandler(AuthenticationException.class)
  ResponseEntity<ProblemDetail> handleAuthentication() {
    return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
        .body(problem(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", UNAUTHENTICATED_DETAIL));
  }

  @ExceptionHandler(AccessDeniedException.class)
  ResponseEntity<ProblemDetail> handleAccessDenied() {
    return ResponseEntity.status(HttpStatus.FORBIDDEN)
        .body(problem(HttpStatus.FORBIDDEN, "FORBIDDEN", FORBIDDEN_DETAIL));
  }

  private static ProblemDetail problem(HttpStatus status, String code, String detail) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
    problem.setProperty("code", code);
    return problem;
  }
}
