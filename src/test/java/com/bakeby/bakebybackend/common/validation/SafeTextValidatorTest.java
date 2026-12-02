package com.bakeby.bakebybackend.common.validation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SafeTextValidatorTest {

  private final SafeTextValidator validator = new SafeTextValidator();

  @Test
  @DisplayName("AC-10: null is valid (absent filter)")
  void nullIsValid() {
    assertThat(validator.isValid(null, null)).isTrue();
  }

  @ParameterizedTest(name = "\"{0}\" is valid")
  @ValueSource(strings = {"Gurugram", "Sector 29", "Bake By – Cyber City", "DLF Phase-2 (East)"})
  @DisplayName("AC-10: plain text is valid")
  void plainTextIsValid(String value) {
    assertThat(validator.isValid(value, null)).isTrue();
  }

  @ParameterizedTest(name = "rejects {0}")
  @ValueSource(
      strings = {
        "<script>alert(1)</script>",
        "a<b",
        "a>b",
        "Guru\u0000gram",
        "Guru\ngram",
        "Guru\u007fgram",
        "\t"
      })
  @DisplayName("AC-10: markup and control characters are rejected")
  void rejectsMarkupAndControlCharacters(String value) {
    assertThat(validator.isValid(value, null)).isFalse();
  }
}
