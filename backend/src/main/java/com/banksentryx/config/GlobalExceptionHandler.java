package com.banksentryx.config;

import com.banksentryx.dto.Dtos.ApiError;
import com.banksentryx.util.JsonUtil;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.Instant;
import java.util.UUID;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private ApiError err(HttpStatus status, String message) {
        return new ApiError(status.getReasonPhrase(), message, UUID.randomUUID().toString(), Instant.now());
    }

    /**
     * Preserve the intended HTTP status of ResponseStatusException (401/404/409/...).
     * Previously the generic Exception handler below caught these and returned 500,
     * which broke the frontend's 401-based redirect and leaked internal messages.
     */
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ApiError> onResponseStatus(ResponseStatusException e) {
        HttpStatusCode code = e.getStatusCode();
        String reason = e.getReason() != null ? e.getReason() : code.toString();
        return ResponseEntity.status(code).headers(new HttpHeaders()).body(err(HttpStatus.resolve(code.value()), reason));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiError> onAccessDenied(AccessDeniedException e) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(err(HttpStatus.FORBIDDEN, e.getMessage() == null ? "ไม่ได้รับอนุญาต" : e.getMessage()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiError> onIllegal(IllegalArgumentException e) {
        return ResponseEntity.badRequest().body(err(HttpStatus.BAD_REQUEST, e.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> onInvalid(MethodArgumentNotValidException e) {
        String msg = e.getBindingResult().getFieldErrors().stream()
                .findFirst().map(f -> f.getField() + ": " + f.getDefaultMessage())
                .orElse("ข้อมูลไม่ถูกต้อง");
        return ResponseEntity.badRequest().body(err(HttpStatus.BAD_REQUEST, msg));
    }

    /** Malformed/missing JSON body — return 400 not 500. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> onNotReadable(HttpMessageNotReadableException e) {
        return ResponseEntity.badRequest().body(err(HttpStatus.BAD_REQUEST, "รูปแบบ JSON ไม่ถูกต้องหรือขาด body"));
    }

    /** Type mismatch (e.g. non-numeric path id) — return 400 not 500. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> onTypeMismatch(MethodArgumentTypeMismatchException e) {
        return ResponseEntity.badRequest().body(err(HttpStatus.BAD_REQUEST, "พารามิเตอร์ไม่ถูกต้อง: " + e.getMessage()));
    }

    @ExceptionHandler(NoHandlerFoundException.class)
    public ResponseEntity<ApiError> onNotFound(NoHandlerFoundException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(err(HttpStatus.NOT_FOUND, "ไม่พบทรัพยากร: " + e.getRequestURL()));
    }

    @ExceptionHandler(NullPointerException.class)
    public ResponseEntity<ApiError> onNpe(NullPointerException e) {
        return ResponseEntity.badRequest().body(err(HttpStatus.BAD_REQUEST, "ข้อมูลคำขอไม่ครบถ้วน"));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> onAny(Exception e) {
        e.printStackTrace();
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(err(HttpStatus.INTERNAL_SERVER_ERROR, "เกิดข้อผิดพลาดภายในเซิร์ฟเวอร์: " + e.getMessage()));
    }

    /** Helper to write a JSON error directly to the response (used by the JWT filter / entry point). */
    public static void writeJsonError(HttpServletResponse resp, HttpStatus status, String message) {
        try {
            resp.setStatus(status.value());
            resp.setContentType("application/json;charset=UTF-8");
            ApiError body = new ApiError(status.getReasonPhrase(), message, UUID.randomUUID().toString(), Instant.now());
            resp.getWriter().write(JsonUtil.toJson(body));
        } catch (Exception ignored) {}
    }
}
