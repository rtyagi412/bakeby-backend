package com.bakeby.bakebybackend.catalog.repository;

import com.bakeby.bakebybackend.catalog.entity.Store;
import com.bakeby.bakebybackend.common.persistence.BaseRepository;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StoreRepository
    extends BaseRepository<Store, UUID>, JpaSpecificationExecutor<Store> {

  /**
   * Active stores with their haversine (great-circle) distance in km from {@code :latitude}, {@code
   * :longitude}, optionally limited to stores that support pickup or delivery. {@code least(1.0,
   * ...)} guards {@code asin} against floating-point values a hair above 1.
   */
  String NEARBY_INNER =
      "SELECT s.id, s.name,"
          + " 2 * 6371.0 * asin(least(1.0, sqrt("
          + " power(sin(radians(s.latitude - :latitude) / 2), 2)"
          + " + cos(radians(:latitude)) * cos(radians(s.latitude))"
          + " * power(sin(radians(s.longitude - :longitude) / 2), 2)))) AS distance"
          + " FROM stores s"
          + " WHERE s.is_active = TRUE"
          + " AND (:pickupOnly = FALSE OR s.supports_pickup = TRUE)"
          + " AND (:deliveryOnly = FALSE OR s.supports_delivery = TRUE)";

  /**
   * Stores within the radius (inclusive, on the unrounded distance), nearest first, ties by name
   * then id. The quoted alias keeps the case the {@link StoreDistance} getter needs.
   */
  String NEARBY_SELECT =
      "SELECT n.id AS id, round(CAST(n.distance AS numeric), 1) AS \"distanceKm\""
          + " FROM ("
          + NEARBY_INNER
          + ") n"
          + " WHERE n.distance <= :radiusKm"
          + " ORDER BY n.distance, n.name, n.id";

  /** Count of the rows {@link #NEARBY_SELECT} would return, for the page total. */
  String NEARBY_COUNT =
      "SELECT count(*) FROM (" + NEARBY_INNER + ") n WHERE n.distance <= :radiusKm";

  /**
   * Returns the ids of active stores within {@code radiusKm} of the point, nearest first (ties by
   * name), with their distance rounded to 0.1 km. The order is fixed in the SQL, so pass an
   * unsorted {@code pageable}.
   *
   * @param latitude the searched latitude in degrees
   * @param longitude the searched longitude in degrees
   * @param radiusKm the radius in km; a store exactly on the edge is included
   * @param pickupOnly only stores that support pickup
   * @param deliveryOnly only stores that support delivery
   * @param pageable the page number and size (unsorted)
   * @return one page of store ids and distances, with the total count
   */
  @Query(value = NEARBY_SELECT, countQuery = NEARBY_COUNT, nativeQuery = true)
  Page<StoreDistance> findNearby(
      @Param("latitude") BigDecimal latitude,
      @Param("longitude") BigDecimal longitude,
      @Param("radiusKm") BigDecimal radiusKm,
      @Param("pickupOnly") boolean pickupOnly,
      @Param("deliveryOnly") boolean deliveryOnly,
      Pageable pageable);
}
