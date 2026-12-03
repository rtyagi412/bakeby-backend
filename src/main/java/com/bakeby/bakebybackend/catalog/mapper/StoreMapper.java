package com.bakeby.bakebybackend.catalog.mapper;

import com.bakeby.bakebybackend.catalog.dto.StoreResponse;
import com.bakeby.bakebybackend.catalog.entity.Store;
import com.bakeby.bakebybackend.common.config.CentralMapperConfig;
import org.mapstruct.Mapper;

/** Maps stores to their public summary. */
@Mapper(config = CentralMapperConfig.class)
public interface StoreMapper {

  StoreResponse toResponse(Store store);
}
