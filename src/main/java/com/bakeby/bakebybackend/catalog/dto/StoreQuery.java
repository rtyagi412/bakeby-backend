package com.bakeby.bakebybackend.catalog.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * Which page of active stores to list. Results are always sorted by store name.
 *
 * @param page the zero-based page number; defaults to 0
 * @param size the number of stores per page, from 1 to 100; defaults to 20
 */
public record StoreQuery(@Min(0) Integer page, @Min(1) @Max(100) Integer size) {

  /** The page number used when none is given. */
  public static final int DEFAULT_PAGE = 0;

  /** The page size used when none is given. */
  public static final int DEFAULT_SIZE = 20;

  public StoreQuery {
    page = page == null ? DEFAULT_PAGE : page;
    size = size == null ? DEFAULT_SIZE : size;
  }
}
