package com.bakeby.bakebybackend.common.exception;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * The only place that builds {@link ErrorDetails}. Client-facing text is fixed and generic: it
 * never echoes a rejected value, an exception message, a stack trace or SQL.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

  static final String VALIDATION_DETAIL = "Request has invalid parameters.";
  static final String TYPE_MISMATCH_MESSAGE = "has an invalid value";
  static final String INVALID_MESSAGE = "is invalid";
  static final String NOT_FOUND_DETAIL = "The requested resource was not found.";
  static final String UNAUTHENTICATED_DETAIL = "Authentication is required.";
  static final String INTERNAL_DETAIL = "An unexpected error occurred.";

  private static final String TYPE_MISMATCH_CODE = "typeMismatch";

  @ExceptionHandler(ResourceNotFoundException.class)
  ResponseEntity<ErrorDetails> handleNotFound(ResourceNotFoundException ex) {
    return build(HttpStatus.NOT_FOUND, NOT_FOUND_DETAIL, ex.getCode(), List.of());
  }

  @ExceptionHandler({NoResourceFoundException.class, NoHandlerFoundException.class})
  ResponseEntity<ErrorDetails> handleNoRoute(Exception ex) {
    log.debug("No handler for request: {}", ex.getClass().getSimpleName());
    return build(HttpStatus.NOT_FOUND, NOT_FOUND_DETAIL, ErrorCode.RESOURCE_NOT_FOUND, List.of());
  }

  @ExceptionHandler(BindException.class)
  ResponseEntity<ErrorDetails> handleBind(BindException ex) {
    List<ErrorDetails.FieldViolation> violations = new ArrayList<>();
    for (FieldError error : ex.getFieldErrors()) {
      violations.add(violation(error.getField(), error));
    }
    for (ObjectError error : ex.getGlobalErrors()) {
      violations.add(violation(error.getObjectName(), error));
    }
    return validationFailed(violations);
  }

  @ExceptionHandler(HandlerMethodValidationException.class)
  ResponseEntity<ErrorDetails> handleMethodValidation(HandlerMethodValidationException ex) {
    List<ErrorDetails.FieldViolation> violations = new ArrayList<>();
    for (ParameterValidationResult result : ex.getParameterValidationResults()) {
      String parameterName = result.getMethodParameter().getParameterName();
      if (result instanceof ParameterErrors errors) {
        for (FieldError error : errors.getFieldErrors()) {
          violations.add(violation(error.getField(), error));
        }
        for (ObjectError error : errors.getGlobalErrors()) {
          violations.add(violation(parameterName, error));
        }
      } else {
        for (MessageSourceResolvable error : result.getResolvableErrors()) {
          violations.add(violation(parameterName, error));
        }
      }
    }
    return validationFailed(violations);
  }

  @ExceptionHandler(MethodArgumentTypeMismatchException.class)
  ResponseEntity<ErrorDetails> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
    return validationFailed(
        List.of(new ErrorDetails.FieldViolation(ex.getName(), TYPE_MISMATCH_MESSAGE)));
  }

  @ExceptionHandler(AuthenticationException.class)
  ResponseEntity<ErrorDetails> handleAuthentication(AuthenticationException ex) {
    return build(
        HttpStatus.UNAUTHORIZED, UNAUTHENTICATED_DETAIL, ErrorCode.UNAUTHENTICATED, List.of());
  }

  @ExceptionHandler(Exception.class)
  ResponseEntity<ErrorDetails> handleUnexpected(Exception ex) {
    log.error("Unexpected error", ex);
    return build(
        HttpStatus.INTERNAL_SERVER_ERROR, INTERNAL_DETAIL, ErrorCode.INTERNAL_ERROR, List.of());
  }

  private ResponseEntity<ErrorDetails> validationFailed(
      List<ErrorDetails.FieldViolation> violations) {
    return build(
        HttpStatus.BAD_REQUEST, VALIDATION_DETAIL, ErrorCode.VALIDATION_FAILED, violations);
  }

  private ResponseEntity<ErrorDetails> build(
      HttpStatus status,
      String detail,
      ErrorCode code,
      List<ErrorDetails.FieldViolation> violations) {
    ErrorDetails body =
        new ErrorDetails(
            status.value(), status.getReasonPhrase(), detail, code.name(), List.copyOf(violations));
    return ResponseEntity.status(status).body(body);
  }

  /**
   * A violation with a client-safe message. A type mismatch gets a fixed text, because Spring's
   * default message for it contains the rejected value. Bean-validation default messages describe
   * the constraint only (for example "must be less than or equal to 100").
   */
  private static ErrorDetails.FieldViolation violation(
      String field, MessageSourceResolvable error) {
    String[] codes = error.getCodes();
    boolean typeMismatch =
        codes != null && Arrays.stream(codes).anyMatch(c -> c.startsWith(TYPE_MISMATCH_CODE));
    if (typeMismatch) {
      return new ErrorDetails.FieldViolation(field, TYPE_MISMATCH_MESSAGE);
    }
    String message = error.getDefaultMessage();
    return new ErrorDetails.FieldViolation(
        field, message == null || message.isBlank() ? INVALID_MESSAGE : message);
  }
}
