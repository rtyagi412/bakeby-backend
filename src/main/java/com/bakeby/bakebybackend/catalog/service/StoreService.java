package com.bakeby.bakebybackend.catalog.service;

import static com.bakeby.bakebybackend.catalog.repository.StoreSpecifications.cityIs;
import static com.bakeby.bakebybackend.catalog.repository.StoreSpecifications.isActive;
import static com.bakeby.bakebybackend.catalog.repository.StoreSpecifications.localityIs;
import static com.bakeby.bakebybackend.catalog.repository.StoreSpecifications.offers;

import com.bakeby.bakebybackend.catalog.dto.Fulfilment;
import com.bakeby.bakebybackend.catalog.dto.NearbyStoreQuery;
import com.bakeby.bakebybackend.catalog.dto.NearbyStoreResponse;
import com.bakeby.bakebybackend.catalog.dto.StoreQuery;
import com.bakeby.bakebybackend.catalog.dto.StoreResponse;
import com.bakeby.bakebybackend.catalog.entity.Store;
import com.bakeby.bakebybackend.catalog.mapper.StoreMapper;
import com.bakeby.bakebybackend.catalog.repository.StoreDistance;
import com.bakeby.bakebybackend.catalog.repository.StoreRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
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
    if (log.isDebugEnabled()) {
      log.debug(
          "Listed stores: filters={}, fulfilment={}, page={}, size={}, count={}",
          filterKeys(query),
          query.fulfilment(),
          query.page(),
          query.size(),
          stores.getNumberOfElements());
    }
    return stores;
  }

  /**
   * Lists the active Bake By stores within a radius of a location, nearest first, with each store's
   * straight-line distance in kilometres, optionally only those offering pickup or delivery, a page
   * at a time.
   */
  @Transactional(readOnly = true)
  public Page<NearbyStoreResponse> listNearbyStores(NearbyStoreQuery query) {
    Page<StoreDistance> rows =
        storeRepository.findNearby(
            query.latitude(),
            query.longitude(),
            query.radiusKm(),
            query.fulfilment() == Fulfilment.PICKUP,
            query.fulfilment() == Fulfilment.DELIVERY,
            PageRequest.of(query.page(), query.size()));
    List<UUID> ids = rows.map(StoreDistance::getId).getContent();
    Map<UUID, Store> stores =
        storeRepository.findAllById(ids).stream()
            .collect(Collectors.toMap(Store::getId, Function.identity()));
    Page<NearbyStoreResponse> nearby =
        rows.map(row -> storeMapper.toNearbyResponse(stores.get(row.getId()), row.getDistanceKm()));
    if (log.isDebugEnabled()) {
      log.debug(
          "Listed nearby stores: params={}, page={}, size={}, count={}",
          nearbyParamKeys(query),
          query.page(),
          query.size(),
          nearby.getNumberOfElements());
    }
    return nearby;
  }

  /**
   * The names of the filters that are set, for logging. The city and locality values are free text
   * from the client and are never logged; only the key names are.
   */
  private static List<String> filterKeys(StoreQuery query) {
    List<String> keys = new ArrayList<>(3);
    if (query.city() != null) {
      keys.add("city");
    }
    if (query.locality() != null) {
      keys.add("locality");
    }
    if (query.fulfilment() != null) {
      keys.add("fulfilment");
    }
    return keys;
  }

  /**
   * The names of the nearby-search parameters that are present, for logging. The latitude and
   * longitude are a customer's location and the radius is derived from it, so their values are
   * never logged (spec C-2); only the key names are. {@code radiusKm} always counts as present
   * because it is defaulted.
   */
  private static List<String> nearbyParamKeys(NearbyStoreQuery query) {
    List<String> keys = new ArrayList<>(List.of("latitude", "longitude", "radiusKm"));
    if (query.fulfilment() != null) {
      keys.add("fulfilment");
    }
    return keys;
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
