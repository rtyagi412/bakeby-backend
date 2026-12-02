package com.bakeby.bakebybackend.common.dto;

import org.springframework.data.domain.Page;

/**
 * Paging metadata of a list response.
 *
 * @param number the zero-based page number that was requested
 * @param size the page size that was requested
 * @param totalElements the number of matching items across all pages
 * @param totalPages the number of pages; 0 when nothing matches
 */
public record PageInfo(int number, int size, long totalElements, int totalPages) {

  /** Paging metadata of the given page. */
  public static PageInfo from(Page<?> page) {
    return new PageInfo(
        page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
  }
}
