package com.bakeby.bakebybackend.catalog.service;

import com.bakeby.bakebybackend.catalog.dto.StoreQuery;
import com.bakeby.bakebybackend.catalog.dto.StoreResponse;
import com.bakeby.bakebybackend.catalog.mapper.StoreMapper;
import com.bakeby.bakebybackend.catalog.repository.StoreRepository;
import com.bakeby.bakebybackend.catalog.repository.StoreSpecifications;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class StoreService {

  private static final Sort BY_NAME_THEN_ID = Sort.by("name", "id");

  private final StoreRepository storeRepository;
  private final StoreMapper storeMapper;

  /**
   * Lists the active Bake By stores a customer can order from, sorted by name, a page at a time.
   * Returns an empty page when there is no match.
   */
  @Transactional(readOnly = true)
  public Page<StoreResponse> listStores(StoreQuery query) {
    Page<StoreResponse> stores =
        storeRepository
            .findAll(
                StoreSpecifications.isActive(),
                PageRequest.of(query.page(), query.size(), BY_NAME_THEN_ID))
            .map(storeMapper::toResponse);
    log.debug(
        "Listed stores: page={}, size={}, count={}",
        query.page(),
        query.size(),
        stores.getNumberOfElements());
    return stores;
  }
}
