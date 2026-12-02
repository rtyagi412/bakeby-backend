package com.bakeby.bakebybackend.catalog.repository;

import com.bakeby.bakebybackend.catalog.dto.Fulfilment;
import com.bakeby.bakebybackend.catalog.entity.Store;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

/**
 * Query predicates for {@link Store}. The optional filters return {@code null} for a {@code null}
 * argument, meaning "no restriction"; callers drop those before combining.
 */
public final class StoreSpecifications {

  private StoreSpecifications() {}

  /** Only stores that are open for orders ({@code is_active = TRUE}). */
  public static Specification<Store> isActive() {
    return (root, query, cb) -> cb.isTrue(root.get("active"));
  }

  /** Stores in this city, matched exactly but ignoring case; {@code null} when city is null. */
  public static Specification<Store> cityIs(String city) {
    if (city == null) {
      return null;
    }
    String value = city.toLowerCase(Locale.ROOT);
    return (root, query, cb) -> cb.equal(cb.lower(root.get("city")), value);
  }

  /**
   * Stores in this locality, matched exactly but ignoring case; {@code null} when locality is null.
   */
  public static Specification<Store> localityIs(String locality) {
    if (locality == null) {
      return null;
    }
    String value = locality.toLowerCase(Locale.ROOT);
    return (root, query, cb) -> cb.equal(cb.lower(root.get("locality")), value);
  }

  /** Stores that offer this fulfilment type; {@code null} when fulfilment is null. */
  public static Specification<Store> offers(Fulfilment fulfilment) {
    if (fulfilment == null) {
      return null;
    }
    String attribute =
        switch (fulfilment) {
          case PICKUP -> "supportsPickup";
          case DELIVERY -> "supportsDelivery";
        };
    return (root, query, cb) -> cb.isTrue(root.get(attribute));
  }
}
