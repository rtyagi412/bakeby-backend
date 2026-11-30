package com.bakeby.bakebybackend.common.exception;

public class ResourceNotFoundException extends RuntimeException {

  public ResourceNotFoundException(String resource, Object id) {
    super(resource + " " + id + " not found");
  }

  public ErrorCode getCode() {
    return ErrorCode.RESOURCE_NOT_FOUND;
  }
}
