package com.bakeby.bakebybackend.common.exception;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/**
 * The single error body of the API. Built only by {@link GlobalExceptionHandler}.
 *
 * @param status the HTTP status code
 * @param title the HTTP reason phrase
 * @param detail a fixed, client-safe description of the problem
 * @param code the machine-readable {@link ErrorCode} name
 * @param errors one entry per invalid field or parameter; left out of the JSON when empty
 */
public record ErrorDetails(
    int status,
    String title,
    String detail,
    String code,
    @JsonInclude(JsonInclude.Include.NON_EMPTY) List<FieldViolation> errors) {

  /**
   * One invalid field or parameter. Never carries the rejected value.
   *
   * @param field the field or request parameter name
   * @param message a generic message about the constraint
   */
  public record FieldViolation(String field, String message) {}
}
