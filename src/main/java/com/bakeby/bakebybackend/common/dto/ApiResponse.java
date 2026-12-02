package com.bakeby.bakebybackend.common.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import org.springframework.data.domain.Page;

/**
 * The success envelope of the API.
 *
 * @param data the payload: a response record, or a list of them
 * @param page paging metadata for list responses; left out of the JSON when null
 * @param <T> the payload type
 */
public record ApiResponse<T>(T data, @JsonInclude(JsonInclude.Include.NON_NULL) PageInfo page) {

  /** A response without paging metadata. */
  public static <T> ApiResponse<T> of(T data) {
    return new ApiResponse<>(data, null);
  }

  /** A list response holding the page content and its paging metadata. */
  public static <T> ApiResponse<List<T>> ofPage(Page<T> page) {
    return new ApiResponse<>(page.getContent(), PageInfo.from(page));
  }
}
