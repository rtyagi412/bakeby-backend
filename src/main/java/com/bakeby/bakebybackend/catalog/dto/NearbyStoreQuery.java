package com.bakeby.bakebybackend.catalog.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * Where to search for active stores, how far around it, and which page of the results. Results are
 * always sorted by distance, nearest first, then by store name.
 *
 * @param latitude the latitude of the location to search around, in degrees; required
 * @param longitude the longitude of the location to search around, in degrees; required
 * @param radiusKm how far from the location to search, in km; a store exactly on the edge counts as
 *     inside; defaults to 5
 * @param fulfilment only stores that offer this: {@code PICKUP} or {@code DELIVERY}
 * @param page the zero-based page number; defaults to 0
 * @param size the number of stores per page, from 1 to 100; defaults to 20
 */
public record NearbyStoreQuery(
    @NotNull BigDecimal latitude,
    @NotNull BigDecimal longitude,
    BigDecimal radiusKm,
    Fulfilment fulfilment,
    @Min(0) Integer page,
    @Min(1) @Max(100) Integer size) {

  /** The search radius in km used when none is given. */
  public static final BigDecimal DEFAULT_RADIUS_KM = new BigDecimal("5");

  public NearbyStoreQuery {
    radiusKm = radiusKm == null ? DEFAULT_RADIUS_KM : radiusKm;
    page = page == null ? StoreQuery.DEFAULT_PAGE : page;
    size = size == null ? StoreQuery.DEFAULT_SIZE : size;
  }
}
