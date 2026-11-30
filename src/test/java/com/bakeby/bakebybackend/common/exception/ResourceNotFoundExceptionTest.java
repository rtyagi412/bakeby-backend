package com.bakeby.bakebybackend.common.exception;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ResourceNotFoundExceptionTest {

  @Test
  void carriesCodeAndMessage() {
    ResourceNotFoundException ex = new ResourceNotFoundException("Store", 42L);

    assertThat(ex.getMessage()).isEqualTo("Store 42 not found");
    assertThat(ex.getCode()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
  }
}
