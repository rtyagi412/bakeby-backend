package com.bakeby.bakebybackend.catalog.service;

import static com.bakeby.bakebybackend.catalog.repository.StoreSpecifications.cityIs;
import static com.bakeby.bakebybackend.catalog.repository.StoreSpecifications.isActive;
import static com.bakeby.bakebybackend.catalog.repository.StoreSpecifications.localityIs;
import static com.bakeby.bakebybackend.catalog.repository.StoreSpecifications.offers;

import com.bakeby.bakebybackend.catalog.dto.StoreQuery;
import com.bakeby.bakebybackend.catalog.dto.StoreResponse;
import com.bakeby.bakebybackend.catalog.entity.Store;
import com.bakeby.bakebybackend.catalog.mapper.StoreMapper;
import com.bakeby.bakebybackend.catalog.repository.StoreRepository;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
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
   * Lists the active Bake By stores a customer can order from, optionally filtered by city,
   * locality and pickup or delivery support, a page at a time.
   */
  @Transactional(readOnly = true)
  public Page<StoreResponse> listStores(StoreQuery query) {
    Page<StoreResponse> stores =
        storeRepository
            .findAll(filtersFor(query), PageRequest.of(query.page(), query.size(), BY_NAME_THEN_ID))
            .map(storeMapper::toResponse);
    log.debug(
        "Listed stores: page={}, size={}, count={}",
        query.page(),
        query.size(),
        stores.getNumberOfElements());
    return stores;
  }

  /**
   * Active stores AND each filter that is set. {@code Specification.allOf} rejects null elements
   * since Spring Data JPA 4.0, so the absent (null) filters are dropped first.
   */
  private static Specification<Store> filtersFor(StoreQuery query) {
    List<Specification<Store>> specifications =
        Stream.of(
                isActive(),
                cityIs(query.city()),
                localityIs(query.locality()),
                offers(query.fulfilment()))
            .filter(Objects::nonNull)
            .toList();
    return Specification.allOf(specifications);
  }
}
