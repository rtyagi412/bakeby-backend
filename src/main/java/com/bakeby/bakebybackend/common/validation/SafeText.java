package com.bakeby.bakebybackend.common.validation;

import static java.lang.annotation.ElementType.FIELD;
import static java.lang.annotation.ElementType.PARAMETER;
import static java.lang.annotation.ElementType.RECORD_COMPONENT;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/**
 * The text must not contain markup characters ({@code <}, {@code >}) or control characters. A
 * {@code null} value is valid. The value is rejected, never cleaned.
 */
@Documented
@Constraint(validatedBy = SafeTextValidator.class)
@Target({FIELD, PARAMETER, RECORD_COMPONENT})
@Retention(RUNTIME)
public @interface SafeText {

  String message() default "contains characters that are not allowed";

  Class<?>[] groups() default {};

  Class<? extends Payload>[] payload() default {};
}
