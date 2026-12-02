package com.bakeby.bakebybackend.catalog.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

import com.bakeby.bakebybackend.catalog.controller.StoreController;
import com.bakeby.bakebybackend.catalog.dto.StoreQuery;
import com.bakeby.bakebybackend.catalog.dto.StoreResponse;
import com.bakeby.bakebybackend.catalog.entity.Store;
import com.bakeby.bakebybackend.catalog.mapper.StoreMapper;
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
}
