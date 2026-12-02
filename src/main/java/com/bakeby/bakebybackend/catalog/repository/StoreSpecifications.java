package com.bakeby.bakebybackend.catalog.repository;

import com.bakeby.bakebybackend.catalog.entity.Store;
import org.springframework.data.jpa.domain.Specification;

/** Query predicates for {@link Store}. */
public final class StoreSpecifications {

  private StoreSpecifications() {}

  /** Only stores that are open for orders ({@code is_active = TRUE}). */
  public static Specification<Store> isActive() {
    return (root, query, cb) -> cb.isTrue(root.get("active"));
  }
}
