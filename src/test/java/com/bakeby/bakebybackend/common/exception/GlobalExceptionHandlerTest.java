package com.bakeby.bakebybackend.common.exception;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;

class GlobalExceptionHandlerTest {

  private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

  @Test
  @DisplayName("R-8: an unexpected exception is a generic 500 that does not echo the message")
  void unexpectedErrorIsGeneric500() {
    RuntimeException ex = new RuntimeException("SQL secret detail");

    ResponseEntity<ErrorDetails> response = handler.handleUnexpected(ex);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    ErrorDetails body = response.getBody();
    assertThat(body).isNotNull();
    assertThat(body.status()).isEqualTo(500);
    assertThat(body.title()).isEqualTo("Internal Server Error");
    assertThat(body.code()).isEqualTo("INTERNAL_ERROR");
    assertThat(body.detail()).isEqualTo("An unexpected error occurred.");
    assertThat(body.errors()).isEmpty();
    assertThat(body.toString()).doesNotContain("SQL secret detail");
  }

  @Test
  @DisplayName("ResourceNotFoundException is 404 RESOURCE_NOT_FOUND without echoing the id")
  void notFoundIs404() {
    UUID id = UUID.fromString("11111111-2222-3333-4444-555555555555");
    ResourceNotFoundException ex = new ResourceNotFoundException("Store", id);

    ResponseEntity<ErrorDetails> response = handler.handleNotFound(ex);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    ErrorDetails body = response.getBody();
    assertThat(body).isNotNull();
    assertThat(body.status()).isEqualTo(404);
    assertThat(body.title()).isEqualTo("Not Found");
    assertThat(body.code()).isEqualTo("RESOURCE_NOT_FOUND");
    assertThat(body.detail()).isEqualTo("The requested resource was not found.");
    assertThat(body.errors()).isEmpty();
    assertThat(body.toString()).doesNotContain(id.toString());
  }

  @Test
  @DisplayName("AuthenticationException is 401 UNAUTHENTICATED with a fixed detail")
  void authenticationErrorIs401() {
    InsufficientAuthenticationException ex =
        new InsufficientAuthenticationException("Full authentication is required");

    ResponseEntity<ErrorDetails> response = handler.handleAuthentication(ex);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    ErrorDetails body = response.getBody();
    assertThat(body).isNotNull();
    assertThat(body.code()).isEqualTo("UNAUTHENTICATED");
    assertThat(body.detail()).isEqualTo("Authentication is required.");
    assertThat(body.toString()).doesNotContain("Full authentication");
  }

  @Test
  @DisplayName("A type-mismatch bind error is 400 VALIDATION_FAILED without the rejected value")
  void typeMismatchBindErrorIs400WithoutRejectedValue() {
    BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "query");
    bindingResult.addError(
        new FieldError(
            "query",
            "page",
            "abc<script>",
            true,
            new String[] {"typeMismatch.query.page", "typeMismatch.page", "typeMismatch"},
            null,
            "Failed to convert value 'abc<script>' to int"));
    BindException ex = new BindException(bindingResult);

    ResponseEntity<ErrorDetails> response = handler.handleBind(ex);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    ErrorDetails body = response.getBody();
    assertThat(body).isNotNull();
    assertThat(body.code()).isEqualTo("VALIDATION_FAILED");
    assertThat(body.detail()).isEqualTo("Request has invalid parameters.");
    assertThat(body.errors())
        .containsExactly(new ErrorDetails.FieldViolation("page", "has an invalid value"));
    assertThat(body.toString()).doesNotContain("abc<script>");
  }

  @Test
  @DisplayName("A constraint bind error keeps the constraint message, not the rejected value")
  void constraintBindErrorIs400WithConstraintMessage() {
    BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "query");
    bindingResult.addError(
        new FieldError(
            "query",
            "size",
            500,
            false,
            new String[] {"Max.query.size", "Max"},
            null,
            "must be less than or equal to 100"));
    BindException ex = new BindException(bindingResult);

    ResponseEntity<ErrorDetails> response = handler.handleBind(ex);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    ErrorDetails body = response.getBody();
    assertThat(body).isNotNull();
    assertThat(body.code()).isEqualTo("VALIDATION_FAILED");
    assertThat(body.errors())
        .containsExactly(
            new ErrorDetails.FieldViolation("size", "must be less than or equal to 100"));
    assertThat(body.toString()).doesNotContain("500");
  }
}
