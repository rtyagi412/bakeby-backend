package com.bakeby.bakebybackend.common.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.regex.Pattern;

/**
 * Validates {@link SafeText}: valid when the value is null or has no match for {@code
 * [<>\p{Cntrl}]}.
 */
public class SafeTextValidator implements ConstraintValidator<SafeText, CharSequence> {

  private static final Pattern NOT_ALLOWED = Pattern.compile("[<>\\p{Cntrl}]");

  @Override
  public boolean isValid(CharSequence value, ConstraintValidatorContext context) {
    return value == null || !NOT_ALLOWED.matcher(value).find();
  }
}
