package com.stanislavsharov.dpp.common.api;

import com.stanislavsharov.dpp.auth.domain.EmailAlreadyRegisteredException;
import com.stanislavsharov.dpp.auth.domain.EmailNotVerifiedException;
import com.stanislavsharov.dpp.auth.domain.InvalidCredentialsException;
import com.stanislavsharov.dpp.auth.domain.InvalidRegistrationException;
import com.stanislavsharov.dpp.organization.domain.OrganizationAlreadyExistsException;
import com.stanislavsharov.dpp.organization.domain.OrganizationNotFoundException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import com.stanislavsharov.dpp.user.domain.UserNotFoundException;
import com.stanislavsharov.dpp.membership.domain.MembershipNotFoundException;
import com.stanislavsharov.dpp.membership.domain.MembershipAlreadyExistsException;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {
    @ExceptionHandler(com.stanislavsharov.dpp.auth.domain.VerificationResendRateLimitException.class)
    public ResponseEntity<ApiError> handleVerificationResendRateLimit(
            com.stanislavsharov.dpp.auth.domain.VerificationResendRateLimitException exception) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, Long.toString(exception.getRetryAfter()))
                .body(new ApiError(429, "VERIFICATION_RESEND_RATE_LIMITED", exception.getMessage(), Instant.now()));
    }
    @ExceptionHandler(com.stanislavsharov.dpp.passport.domain.PassportDataInvalidException.class)
    public ResponseEntity<Map<String, Object>> handlePassportDataInvalid(
            com.stanislavsharov.dpp.passport.domain.PassportDataInvalidException exception) {
        return ResponseEntity.status(422).body(Map.of(
                "code", "PASSPORT_DATA_INVALID", "valid", false, "errors", exception.getErrors()));
    }
    @ExceptionHandler(com.stanislavsharov.dpp.auth.domain.EmailNotVerifiedException.class)
    public ResponseEntity<ApiError> handleEmailNotVerified(
            EmailNotVerifiedException exception
    ) {
        return error(
                HttpStatus.FORBIDDEN,
                "EMAIL_NOT_VERIFIED",
                exception.getMessage()
        );
    }
    @ExceptionHandler(com.stanislavsharov.dpp.passportdraft.domain.PassportDraftNotFoundException.class)
    public ResponseEntity<ApiError> handlePassportDraftNotFound(
            com.stanislavsharov.dpp.passportdraft.domain.PassportDraftNotFoundException exception) {
        return error(HttpStatus.NOT_FOUND, "PASSPORT_DRAFT_NOT_FOUND", exception.getMessage());
    }

    @ExceptionHandler(com.stanislavsharov.dpp.auth.domain.InvalidVerificationTokenException.class)
    public ResponseEntity<ApiError> handleInvalidVerificationToken(
            com.stanislavsharov.dpp.auth.domain.InvalidVerificationTokenException exception) {
        return error(HttpStatus.BAD_REQUEST, "INVALID_VERIFICATION_TOKEN", exception.getMessage());
    }

    @ExceptionHandler(org.springframework.security.access.AccessDeniedException.class)
    public ResponseEntity<ApiError> handleAccessDenied() {
        return error(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "You do not have permission to perform this action");
    }

    @ExceptionHandler(InvalidParameterException.class)
    public ResponseEntity<ApiError> handleInvalidParameter(InvalidParameterException exception) {
        return error(HttpStatus.BAD_REQUEST, "INVALID_PARAMETER", exception.getMessage());
    }

    @ExceptionHandler(com.stanislavsharov.dpp.auth.domain.LoginRateLimitException.class)
    public ResponseEntity<ApiError> handleLoginRateLimit(
            com.stanislavsharov.dpp.auth.domain.LoginRateLimitException exception) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, Long.toString(exception.getRetryAfter()))
                .body(new ApiError(429, "LOGIN_RATE_LIMITED", exception.getMessage(), Instant.now()));
    }

    @ExceptionHandler(OrganizationAlreadyExistsException.class)
    public ResponseEntity<ApiError> handleOrganizationAlreadyExists(OrganizationAlreadyExistsException exception) {
        return error(HttpStatus.CONFLICT, "ORGANIZATION_ALREADY_EXISTS", exception.getMessage());
    }

    @ExceptionHandler(OrganizationNotFoundException.class)
    public ResponseEntity<ApiError> handleOrganizationNotFound(OrganizationNotFoundException exception) {
        return error(HttpStatus.NOT_FOUND, "ORGANIZATION_NOT_FOUND", exception.getMessage());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiError> handleDataIntegrityViolation() {
        return error(HttpStatus.CONFLICT, "DATA_INTEGRITY_VIOLATION",
                "Operation conflicts with existing data or related records");
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<ApiError> handleConcurrentModification() {
        return error(HttpStatus.CONFLICT, "CONCURRENT_MODIFICATION",
                "Record was changed or deleted by another request");
    }

    @ExceptionHandler(org.springframework.web.server.ResponseStatusException.class)
    public ResponseEntity<ApiError> handleResponseStatus(org.springframework.web.server.ResponseStatusException exception) {
        return ResponseEntity.status(exception.getStatusCode()).body(new ApiError(
                exception.getStatusCode().value(), "REQUEST_REJECTED", exception.getReason(), Instant.now()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpectedException(Exception exception) {
        logger.error("Unexpected API error", exception);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_SERVER_ERROR", "An unexpected error occurred");
    }

    @ExceptionHandler(EmailAlreadyRegisteredException.class)
    public ResponseEntity<ApiError> handleEmailAlreadyRegistered(
            EmailAlreadyRegisteredException exception
    ) {
        return error(
                HttpStatus.CONFLICT,
                "EMAIL_ALREADY_REGISTERED",
                exception.getMessage()
        );
    }

    @ExceptionHandler(InvalidRegistrationException.class)
    public ResponseEntity<ApiError> handleInvalidRegistration(
            InvalidRegistrationException exception
    ) {
        return error(
                HttpStatus.BAD_REQUEST,
                "INVALID_REGISTRATION",
                exception.getMessage()
        );
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ApiError> handleInvalidCredentials(
            InvalidCredentialsException exception
    ) {
        return error(
                HttpStatus.UNAUTHORIZED,
                "INVALID_CREDENTIALS",
                exception.getMessage()
        );
    }

    @ExceptionHandler(UserNotFoundException.class)
    public ResponseEntity<ApiError> handleUserNotFound(
            UserNotFoundException exception
    ) {
        return error(
                HttpStatus.NOT_FOUND,
                "USER_NOT_FOUND",
                exception.getMessage()
        );
    }

    @ExceptionHandler(MembershipNotFoundException.class)
    public ResponseEntity<ApiError> handleMembershipNotFound(
            MembershipNotFoundException exception
    ) {
        return error(
                HttpStatus.NOT_FOUND,
                "MEMBERSHIP_NOT_FOUND",
                exception.getMessage()
        );
    }

    @ExceptionHandler(MembershipAlreadyExistsException.class)
    public ResponseEntity<ApiError> handleMembershipAlreadyExists(
            MembershipAlreadyExistsException exception
    ) {
        return error(
                HttpStatus.CONFLICT,
                "MEMBERSHIP_ALREADY_EXISTS",
                exception.getMessage()
        );
    }


    // Keep Spring MVC errors (including 405 and 415) in the same API contract,
    // preserving their status and headers such as Allow.
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception exception, Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request
    ) {
        HttpStatus httpStatus = HttpStatus.resolve(status.value());
        String code = httpStatus == null ? "HTTP_ERROR" : httpStatus.name();
        String message = httpStatus == null ? "Request failed" : httpStatus.getReasonPhrase();
        Map<String, String> errors = new LinkedHashMap<>();

        if (exception instanceof MethodArgumentNotValidException validationException) {
            code = "VALIDATION_FAILED";
            message = "Request validation failed";
            validationException.getBindingResult().getFieldErrors().forEach(fieldError ->
                    errors.putIfAbsent(fieldError.getField(), fieldError.getDefaultMessage() == null
                            ? "Invalid value" : fieldError.getDefaultMessage()));
        } else if (exception instanceof MethodArgumentTypeMismatchException mismatchException) {
            code = "INVALID_PARAMETER";
            message = UUID.class.equals(mismatchException.getRequiredType())
                    ? "Parameter '" + mismatchException.getName() + "' must be a valid UUID"
                    : "Invalid value for parameter '" + mismatchException.getName() + "'";
        } else if (exception instanceof HttpMessageNotReadableException) {
            code = "INVALID_REQUEST_BODY";
            message = "Request body is missing or contains invalid JSON";
        }

        ApiError apiError = new ApiError(status.value(), code, message, Instant.now(), errors);
        return super.handleExceptionInternal(exception, apiError, headers, status, request);
    }

    private ResponseEntity<ApiError> error(HttpStatus status, String code, String message) {
        return ResponseEntity.status(status).body(new ApiError(status.value(), code, message, Instant.now()));
    }
}
