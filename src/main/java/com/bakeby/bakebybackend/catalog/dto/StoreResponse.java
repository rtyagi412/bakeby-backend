package com.bakeby.bakebybackend.catalog.dto;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * A summary of a Bake By store a customer can order from.
 *
 * @param id the store id
 * @param name the display name
 * @param slug the URL-friendly name
 * @param addressLine1 the first address line
 * @param addressLine2 the second address line, or null
 * @param locality the neighbourhood or sector
 * @param city the city
 * @param phone the store phone number
 * @param supportsPickup whether customers can collect orders at the store
 * @param supportsDelivery whether the store delivers orders
 * @param latitude the latitude in degrees, 6 decimal places
 * @param longitude the longitude in degrees, 6 decimal places
 */
public record StoreResponse(
    UUID id,
    String name,
    String slug,
    String addressLine1,
    String addressLine2,
    String locality,
    String city,
    String phone,
    boolean supportsPickup,
    boolean supportsDelivery,
    BigDecimal latitude,
    BigDecimal longitude) {}
