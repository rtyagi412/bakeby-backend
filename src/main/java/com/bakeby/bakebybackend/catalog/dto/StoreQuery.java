package com.bakeby.bakebybackend.catalog.dto;

import com.bakeby.bakebybackend.common.validation.SafeText;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Which active stores to list and which page of them. All filters are optional and combine with
 * AND. Results are always sorted by store name.
 *
 * @param city only stores in this city, matched exactly but ignoring case (for example "Gurugram");
 *     1 to 100 characters, not blank
 * @param locality only stores in this locality, matched exactly but ignoring case (for example
 *     "Sector 29"); 1 to 100 characters, not blank
 * @param fulfilment only stores that offer this: {@code PICKUP} or {@code DELIVERY}
 * @param page the zero-based page number; defaults to 0
 * @param size the number of stores per page, from 1 to 100; defaults to 20
 */
public record StoreQuery(
    @Size(min = 1, max = 100)
        @Pattern(regexp = "(?s).*\\S.*", message = "must not be blank")
        @SafeText
        String city,
    @Size(min = 1, max = 100)
        @Pattern(regexp = "(?s).*\\S.*", message = "must not be blank")
        @SafeText
        String locality,
    Fulfilment fulfilment,
    @Min(0) Integer page,
    @Min(1) @Max(100) Integer size) {

  /** The page number used when none is given. */
  public static final int DEFAULT_PAGE = 0;

  /** The page size used when none is given. */
  public static final int DEFAULT_SIZE = 20;

  public StoreQuery {
    page = page == null ? DEFAULT_PAGE : page;
    size = size == null ? DEFAULT_SIZE : size;
  }
}
