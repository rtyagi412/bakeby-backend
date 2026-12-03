package com.bakeby.bakebybackend.catalog.controller;

import com.bakeby.bakebybackend.catalog.dto.NearbyStoreQuery;
import com.bakeby.bakebybackend.catalog.dto.NearbyStoreResponse;
import com.bakeby.bakebybackend.catalog.dto.StoreQuery;
import com.bakeby.bakebybackend.catalog.dto.StoreResponse;
import com.bakeby.bakebybackend.catalog.service.StoreService;
import com.bakeby.bakebybackend.common.dto.ApiResponse;
import com.bakeby.bakebybackend.common.web.ApiPaths;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping(ApiPaths.V1 + "/stores")
@RequiredArgsConstructor
public class StoreController {

  private final StoreService storeService;

  /**
   * Lists the active stores, sorted by name, a page at a time, optionally filtered by {@code city},
   * {@code locality} (both exact, ignoring case) and {@code fulfilment} ({@code PICKUP} or {@code
   * DELIVERY}). Public: no token needed.
   */
  @GetMapping
  public ApiResponse<List<StoreResponse>> listStores(@Valid @ModelAttribute StoreQuery query) {
    return ApiResponse.ofPage(storeService.listStores(query));
  }

  /**
   * Lists the active stores within {@code radiusKm} (default 5, at most 25) of {@code latitude},
   * {@code longitude}, nearest first, each with its straight-line distance in km, a page at a time,
   * optionally filtered by {@code fulfilment} ({@code PICKUP} or {@code DELIVERY}). Public: no
   * token needed.
   */
  @GetMapping("/nearby")
  public ApiResponse<List<NearbyStoreResponse>> listNearbyStores(
      @Valid @ModelAttribute NearbyStoreQuery query) {
    return ApiResponse.ofPage(storeService.listNearbyStores(query));
  }
}
