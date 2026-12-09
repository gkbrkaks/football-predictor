package com.ninetyduel.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.ninetyduel.i18n.ServerMessages;

import java.util.Map;

@RestControllerAdvice
@lombok.extern.slf4j.Slf4j
public class GlobalExceptionHandler {

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<Map<String, String>> handleApiException(ApiException ex) {
        if (ex.getCode() != null) {
            return ResponseEntity.status(ex.getStatus()).body(Map.of("error", ServerMessages.forRequest(ex.getMessage()), "code", ex.getCode()));
        }
        return ResponseEntity.status(ex.getStatus()).body(Map.of("error", ServerMessages.forRequest(ex.getMessage())));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> handleValidation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(err -> err.getField() + ": " + ServerMessages.forRequest(err.getDefaultMessage()))
                .orElse(ServerMessages.forRequest("Geçersiz istek"));
        return ResponseEntity.badRequest().body(Map.of("error", message));
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<Map<String, String>> handleAuth(AuthenticationException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("error", ServerMessages.forRequest("Oturum geçersiz. Tekrar giriş yap.")));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, String>> handleAccessDenied(AccessDeniedException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Map.of("error", ServerMessages.forRequest("Bu işlem için giriş yapmalısın.")));
    }

    @ExceptionHandler({org.springframework.http.converter.HttpMessageNotReadableException.class,
            org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class,
            org.springframework.web.bind.MissingServletRequestParameterException.class})
    public ResponseEntity<Map<String, String>> handleBadRequest(Exception ex) {
        return ResponseEntity.badRequest().body(Map.of("error", ServerMessages.forRequest("Geçersiz istek")));
    }

    @ExceptionHandler(org.springframework.web.servlet.resource.NoResourceFoundException.class)
    public ResponseEntity<Map<String, String>> handleNotFound(Exception ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", ServerMessages.forRequest("Bulunamadı")));
    }

    @ExceptionHandler(org.springframework.web.HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<Map<String, String>> handleMethod(Exception ex) {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).body(Map.of("error", ServerMessages.forRequest("Desteklenmeyen istek")));
    }

    /** Concurrent updates / unique keys (double tap on "join", two devices at once): ask to retry. */
    @ExceptionHandler({org.springframework.dao.DataIntegrityViolationException.class,
            org.springframework.orm.ObjectOptimisticLockingFailureException.class})
    public ResponseEntity<Map<String, String>> handleConflict(Exception ex) {
        log.warn("Conflict: {}", org.springframework.core.NestedExceptionUtils.getMostSpecificCause(ex).getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", ServerMessages.forRequest("İşlem çakıştı, lütfen tekrar dene")));
    }

    @ExceptionHandler(org.springframework.web.server.ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> handleStatus(org.springframework.web.server.ResponseStatusException ex) {
        return ResponseEntity.status(ex.getStatusCode())
                .body(Map.of("error", ServerMessages.forRequest(ex.getReason() != null ? ex.getReason() : "Hata")));
    }

    /** Anything unexpected: a real 500 with an id to find the stack trace in the log. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, String>> handleUnexpected(Exception ex) {
        String errorId = java.util.UUID.randomUUID().toString().substring(0, 8);
        log.error("Unexpected error [{}]", errorId, ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("error", ServerMessages.forRequest("Beklenmeyen bir hata oluştu"), "errorId", errorId));
    }
}
