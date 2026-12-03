package com.bakeby.bakebybackend.catalog.mapper;

import com.bakeby.bakebybackend.catalog.dto.NearbyStoreResponse;
import com.bakeby.bakebybackend.catalog.dto.StoreResponse;
import com.bakeby.bakebybackend.catalog.entity.Store;
import com.bakeby.bakebybackend.common.config.CentralMapperConfig;
import java.math.BigDecimal;
import org.mapstruct.Mapper;

/** Maps stores to their public summary. */
@Mapper(config = CentralMapperConfig.class)
public interface StoreMapper {

  StoreResponse toResponse(Store store);

  /** Maps a store and its distance from the searched location to a nearby-store summary. */
  NearbyStoreResponse toNearbyResponse(Store store, BigDecimal distanceKm);
}
