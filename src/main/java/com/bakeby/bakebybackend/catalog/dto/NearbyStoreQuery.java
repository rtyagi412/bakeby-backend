package com.bakeby.bakebybackend.catalog.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * Where to search for active stores, how far around it, and which page of the results. Results are
 * always sorted by distance, nearest first, then by store name.
 *
 * @param latitude the latitude of the location to search around, in degrees, from -90 to 90
 *     inclusive, at most 8 decimal places; required
 * @param longitude the longitude of the location to search around, in degrees, from -180 to 180
 *     inclusive, at most 8 decimal places; required
 * @param radiusKm how far from the location to search, in km, more than 0 and at most 25, at most 3
 *     decimal places; a store exactly on the edge counts as inside; defaults to 5
 * @param fulfilment only stores that offer this: {@code PICKUP} or {@code DELIVERY}
 * @param page the zero-based page number; defaults to 0
 * @param size the number of stores per page, from 1 to 100; defaults to 20
 */
public record NearbyStoreQuery(
    @NotNull @DecimalMin("-90") @DecimalMax("90") @Digits(integer = 3, fraction = 8)
        BigDecimal latitude,
    @NotNull @DecimalMin("-180") @DecimalMax("180") @Digits(integer = 3, fraction = 8)
        BigDecimal longitude,
    @DecimalMin(value = "0", inclusive = false) @DecimalMax("25") @Digits(integer = 2, fraction = 3)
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
