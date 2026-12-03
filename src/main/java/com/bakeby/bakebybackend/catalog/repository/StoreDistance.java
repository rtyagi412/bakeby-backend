package com.bakeby.bakebybackend.catalog.repository;

import java.math.BigDecimal;
import java.util.UUID;

/** A store id and its straight-line distance in km, rounded to 0.1. */
public interface StoreDistance {

  /** The store id. */
  UUID getId();

  /** The straight-line distance from the searched location in km, rounded to 0.1. */
  BigDecimal getDistanceKm();
}
