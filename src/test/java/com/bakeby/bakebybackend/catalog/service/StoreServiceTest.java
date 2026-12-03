package com.bakeby.bakebybackend.catalog.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

import com.bakeby.bakebybackend.catalog.controller.StoreController;
import com.bakeby.bakebybackend.catalog.dto.Fulfilment;
import com.bakeby.bakebybackend.catalog.dto.NearbyStoreQuery;
import com.bakeby.bakebybackend.catalog.dto.NearbyStoreResponse;
import com.bakeby.bakebybackend.catalog.dto.StoreQuery;
import com.bakeby.bakebybackend.catalog.dto.StoreResponse;
import com.bakeby.bakebybackend.catalog.entity.Store;
import com.bakeby.bakebybackend.catalog.mapper.StoreMapper;
import com.bakeby.bakebybackend.catalog.repository.StoreDistance;
import com.bakeby.bakebybackend.catalog.repository.StoreRepository;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.transaction.annotation.Transactional;

@ExtendWith(MockitoExtension.class)
class StoreServiceTest {

  @Mock private StoreRepository storeRepository;

  @Mock private StoreMapper storeMapper;

  @InjectMocks private StoreService storeService;

  @Test
  @DisplayName("AC-13: listStores(StoreQuery) is public, returns Page<StoreResponse>, read-only tx")
  void listStoresIsAReadOnlyCapability() throws Exception {
    Method method = StoreService.class.getMethod("listStores", StoreQuery.class);

    assertThat(Modifier.isPublic(method.getModifiers())).isTrue();
    assertThat(method.getReturnType()).isEqualTo(Page.class);
    assertThat(method.getGenericReturnType()).isInstanceOf(ParameterizedType.class);
    assertThat(((ParameterizedType) method.getGenericReturnType()).getActualTypeArguments())
        .containsExactly(StoreResponse.class);
    Transactional transactional = method.getAnnotation(Transactional.class);
    assertThat(transactional).isNotNull();
    assertThat(transactional.readOnly()).isTrue();
    assertThat(Arrays.stream(StoreController.class.getDeclaredMethods()).map(Method::getName))
        .contains("listStores");
  }

  @Test
  @DisplayName("AC-2 / AC-9: pages with Sort.by(name, id) and maps each store through StoreMapper")
  void mapsAndSortsByNameThenId() {
    Store store = mock(Store.class);
    StoreResponse response =
        new StoreResponse(
            UUID.fromString("0193a8f2-6c1e-7b3a-9d2e-4f5a6b7c8d9e"),
            "Bake By – Cyber City",
            "bake-by-cyber-city",
            "Unit G-07, Tower B",
            "DLF Cyber City",
            "Cyber City",
            "Gurugram",
            "+91 124 5550 0102",
            true,
            true,
            new BigDecimal("28.495000"),
            new BigDecimal("77.089000"));
    PageRequest expected = PageRequest.of(2, 2, Sort.by("name", "id"));
    given(storeRepository.findAll(any(Specification.class), any(Pageable.class)))
        .willReturn(new PageImpl<>(List.of(store), expected, 5));
    given(storeMapper.toResponse(store)).willReturn(response);
    ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);

    Page<StoreResponse> result = storeService.listStores(new StoreQuery(null, null, null, 2, 2));

    then(storeRepository).should().findAll(any(Specification.class), pageable.capture());
    assertThat(pageable.getValue()).isEqualTo(expected);
    assertThat(pageable.getValue().getSort())
        .containsExactly(Sort.Order.asc("name"), Sort.Order.asc("id"));
    then(storeMapper).should().toResponse(eq(store));
    assertThat(result.getContent()).containsExactly(response);
    assertThat(result.getNumber()).isEqualTo(2);
    assertThat(result.getSize()).isEqualTo(2);
    assertThat(result.getTotalElements()).isEqualTo(5);
  }

  @Test
  @DisplayName("AC-1: StoreQuery defaults a missing page to 0 and size to 20")
  void storeQueryDefaultsMissingPagingValues() {
    StoreQuery query = new StoreQuery(null, null, null, null, null);

    assertThat(query.page()).isEqualTo(StoreQuery.DEFAULT_PAGE).isZero();
    assertThat(query.size()).isEqualTo(StoreQuery.DEFAULT_SIZE).isEqualTo(20);
    assertThat(new StoreQuery(null, null, null, 3, 50).page()).isEqualTo(3);
    assertThat(new StoreQuery(null, null, null, 3, 50).size()).isEqualTo(50);
  }

  @Test
  @DisplayName(
      "AC-15: listNearbyStores(NearbyStoreQuery) is public, returns Page<NearbyStoreResponse>,"
          + " read-only tx; controller method is listNearbyStores")
  void listNearbyStoresIsAReadOnlyCapability() throws Exception {
    Method method = StoreService.class.getMethod("listNearbyStores", NearbyStoreQuery.class);

    assertThat(Modifier.isPublic(method.getModifiers())).isTrue();
    assertThat(method.getReturnType()).isEqualTo(Page.class);
    assertThat(method.getGenericReturnType()).isInstanceOf(ParameterizedType.class);
    assertThat(((ParameterizedType) method.getGenericReturnType()).getActualTypeArguments())
        .containsExactly(NearbyStoreResponse.class);
    Transactional transactional = method.getAnnotation(Transactional.class);
    assertThat(transactional).isNotNull();
    assertThat(transactional.readOnly()).isTrue();
    assertThat(StoreController.class.getMethod("listNearbyStores", NearbyStoreQuery.class))
        .isNotNull();
  }

  @Test
  @DisplayName(
      "AC-2 / AC-8 / AC-9: keeps the repository's distance order, passes fulfilment flags and"
          + " paging, maps each store through StoreMapper")
  void keepsDistanceOrderAndMapsEachStore() {
    UUID nearId = UUID.fromString("0193a8f2-6c1e-7b3a-9d2e-4f5a6b7c8d01");
    UUID farId = UUID.fromString("0193a8f2-6c1e-7b3a-9d2e-4f5a6b7c8d02");
    StoreDistance nearRow = mock(StoreDistance.class);
    StoreDistance farRow = mock(StoreDistance.class);
    given(nearRow.getId()).willReturn(nearId);
    given(nearRow.getDistanceKm()).willReturn(new BigDecimal("3.7"));
    given(farRow.getId()).willReturn(farId);
    given(farRow.getDistanceKm()).willReturn(new BigDecimal("7.2"));
    Store nearStore = mock(Store.class);
    Store farStore = mock(Store.class);
    given(nearStore.getId()).willReturn(nearId);
    given(farStore.getId()).willReturn(farId);
    NearbyStoreResponse nearResponse = nearbyResponse(nearId, "Near", "3.7");
    NearbyStoreResponse farResponse = nearbyResponse(farId, "Far", "7.2");
    BigDecimal latitude = new BigDecimal("28.4595");
    BigDecimal longitude = new BigDecimal("77.0266");
    BigDecimal radiusKm = new BigDecimal("25");
    PageRequest pageRequest = PageRequest.of(1, 2);
    given(
            storeRepository.findNearby(
                eq(latitude),
                eq(longitude),
                eq(radiusKm),
                eq(true),
                eq(false),
                any(Pageable.class)))
        .willReturn(new PageImpl<>(List.of(nearRow, farRow), pageRequest, 5));
    given(storeRepository.findAllById(List.of(nearId, farId)))
        .willReturn(List.of(farStore, nearStore));
    given(storeMapper.toNearbyResponse(nearStore, new BigDecimal("3.7"))).willReturn(nearResponse);
    given(storeMapper.toNearbyResponse(farStore, new BigDecimal("7.2"))).willReturn(farResponse);
    ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);

    Page<NearbyStoreResponse> result =
        storeService.listNearbyStores(
            new NearbyStoreQuery(latitude, longitude, radiusKm, Fulfilment.PICKUP, 1, 2));

    then(storeRepository)
        .should()
        .findNearby(
            eq(latitude), eq(longitude), eq(radiusKm), eq(true), eq(false), pageable.capture());
    assertThat(pageable.getValue()).isEqualTo(pageRequest);
    assertThat(pageable.getValue().getSort().isUnsorted()).isTrue();
    assertThat(result.getContent()).containsExactly(nearResponse, farResponse);
    assertThat(result.getNumber()).isEqualTo(1);
    assertThat(result.getSize()).isEqualTo(2);
    assertThat(result.getTotalElements()).isEqualTo(5);
  }

  @Test
  @DisplayName("AC-1 / AC-8: no radius means 5 km; DELIVERY sets only the deliveryOnly flag")
  void defaultRadiusAndDeliveryFlagReachTheRepository() {
    BigDecimal latitude = new BigDecimal("28.4595");
    BigDecimal longitude = new BigDecimal("77.0266");
    given(
            storeRepository.findNearby(
                any(BigDecimal.class),
                any(BigDecimal.class),
                any(BigDecimal.class),
                eq(false),
                eq(true),
                any(Pageable.class)))
        .willReturn(new PageImpl<StoreDistance>(List.of(), PageRequest.of(0, 20), 0));

    Page<NearbyStoreResponse> result =
        storeService.listNearbyStores(
            new NearbyStoreQuery(latitude, longitude, null, Fulfilment.DELIVERY, null, null));

    then(storeRepository)
        .should()
        .findNearby(latitude, longitude, new BigDecimal("5"), false, true, PageRequest.of(0, 20));
    assertThat(result.getContent()).isEmpty();
    assertThat(result.getTotalElements()).isZero();
  }

  private static NearbyStoreResponse nearbyResponse(UUID id, String name, String distanceKm) {
    return new NearbyStoreResponse(
        id,
        name,
        name.toLowerCase(),
        "Line 1",
        null,
        "Locality",
        "Gurugram",
        "+91 124 5550 0100",
        true,
        true,
        new BigDecimal("28.468500"),
        new BigDecimal("77.063100"),
        new BigDecimal(distanceKm));
  }
}
