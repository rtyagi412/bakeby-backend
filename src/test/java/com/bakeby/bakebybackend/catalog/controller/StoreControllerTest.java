package com.bakeby.bakebybackend.catalog.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.times;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bakeby.bakebybackend.catalog.dto.Fulfilment;
import com.bakeby.bakebybackend.catalog.dto.NearbyStoreQuery;
import com.bakeby.bakebybackend.catalog.dto.NearbyStoreResponse;
import com.bakeby.bakebybackend.catalog.dto.StoreQuery;
import com.bakeby.bakebybackend.catalog.dto.StoreResponse;
import com.bakeby.bakebybackend.catalog.service.StoreService;
import com.bakeby.bakebybackend.common.config.RestAuthenticationEntryPoint;
import com.bakeby.bakebybackend.common.config.SecurityConfig;
import com.bakeby.bakebybackend.common.exception.GlobalExceptionHandler;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@WebMvcTest(StoreController.class)
@Import({SecurityConfig.class, RestAuthenticationEntryPoint.class, GlobalExceptionHandler.class})
class StoreControllerTest {

  private static final String STORES = "/api/v1/stores";

  private static final List<String> SUMMARY_FIELDS =
      List.of(
          "id",
          "name",
          "slug",
          "addressLine1",
          "addressLine2",
          "locality",
          "city",
          "phone",
          "supportsPickup",
          "supportsDelivery",
          "latitude",
          "longitude");

  private static final List<String> FORBIDDEN_FIELDS =
      List.of(
          "code",
          "description",
          "email",
          "state",
          "postalCode",
          "countryCode",
          "timezone",
          "active",
          "isActive",
          "openedOn",
          "createdAt",
          "updatedAt");

  private static final UUID CYBER_CITY_ID = UUID.fromString("0193a8f2-6c1e-7b3a-9d2e-4f5a6b7c8d9e");

  private static final StoreResponse CYBER_CITY =
      new StoreResponse(
          CYBER_CITY_ID,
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

  private static final StoreResponse SECTOR_29 =
      new StoreResponse(
          UUID.fromString("0193a8f2-6c1e-7b3a-9d2e-4f5a6b7c8d9f"),
          "Bake By – Sector 29",
          "bake-by-sector-29",
          "Shop 14, Main Market",
          null,
          "Sector 29",
          "Gurugram",
          "+91 124 5550 0101",
          true,
          true,
          new BigDecimal("28.468500"),
          new BigDecimal("77.063100"));

  @Autowired private MockMvc mockMvc;

  @MockitoBean private StoreService storeService;

  @Test
  @DisplayName("AC-3: each item has exactly the 12 summary fields with the spec values")
  void itemHasExactlyTheSummaryFields() throws Exception {
    given(storeService.listStores(any(StoreQuery.class)))
        .willReturn(new PageImpl<>(List.of(CYBER_CITY, SECTOR_29), PageRequest.of(0, 20), 2));

    MvcResult result =
        mockMvc
            .perform(get(STORES))
            .andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.data.length()").value(2))
            .andExpect(
                jsonPath("$.data[0].keys()")
                    .value(Matchers.containsInAnyOrder(SUMMARY_FIELDS.toArray())))
            .andExpect(
                jsonPath("$.data[1].keys()")
                    .value(Matchers.containsInAnyOrder(SUMMARY_FIELDS.toArray())))
            .andExpect(jsonPath("$.data[0].id").value(CYBER_CITY_ID.toString()))
            .andExpect(jsonPath("$.data[0].name").value("Bake By – Cyber City"))
            .andExpect(jsonPath("$.data[0].slug").value("bake-by-cyber-city"))
            .andExpect(jsonPath("$.data[0].addressLine1").value("Unit G-07, Tower B"))
            .andExpect(jsonPath("$.data[0].addressLine2").value("DLF Cyber City"))
            .andExpect(jsonPath("$.data[0].locality").value("Cyber City"))
            .andExpect(jsonPath("$.data[0].city").value("Gurugram"))
            .andExpect(jsonPath("$.data[0].phone").value("+91 124 5550 0102"))
            .andExpect(jsonPath("$.data[0].supportsPickup").value(true))
            .andExpect(jsonPath("$.data[0].supportsDelivery").value(true))
            .andExpect(jsonPath("$.data[0].latitude").value(28.495))
            .andExpect(jsonPath("$.data[0].longitude").value(77.089))
            .andExpect(jsonPath("$.data[1].addressLine2").value(Matchers.nullValue()))
            .andExpect(jsonPath("$.page.number").value(0))
            .andExpect(jsonPath("$.page.size").value(20))
            .andExpect(jsonPath("$.page.totalElements").value(2))
            .andExpect(jsonPath("$.page.totalPages").value(1))
            .andReturn();

    String body = result.getResponse().getContentAsString();
    assertThat(body).contains("\"addressLine2\":null").contains("\"latitude\":28.495000");
    assertThat(FORBIDDEN_FIELDS)
        .allSatisfy(name -> assertThat(body).doesNotContain("\"" + name + "\""));
  }

  @Test
  @DisplayName("AC-1 / AC-9: page and size are bound and default to 0 and 20")
  void bindsPagingParametersWithDefaults() throws Exception {
    given(storeService.listStores(any(StoreQuery.class)))
        .willReturn(new PageImpl<StoreResponse>(List.of(), PageRequest.of(0, 20), 0));
    ArgumentCaptor<StoreQuery> captor = ArgumentCaptor.forClass(StoreQuery.class);

    mockMvc.perform(get(STORES)).andExpect(status().isOk());
    mockMvc.perform(get(STORES).param("page", "2").param("size", "100")).andExpect(status().isOk());

    then(storeService).should(times(2)).listStores(captor.capture());
    assertThat(captor.getAllValues())
        .containsExactly(
            new StoreQuery(null, null, null, 0, 20), new StoreQuery(null, null, null, 2, 100));
  }

  @ParameterizedTest(name = "{0}={1} -> 400 naming {0}")
  @CsvSource({"size, 0", "size, 101", "page, -1", "page, abc"})
  @DisplayName("AC-11: bad paging values are 400 VALIDATION_FAILED naming the parameter")
  void rejectsBadPaging(String parameter, String value) throws Exception {
    MvcResult result =
        mockMvc
            .perform(get(STORES).param(parameter, value))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
            .andExpect(jsonPath("$.detail").value("Request has invalid parameters."))
            .andExpect(jsonPath("$.errors.length()").value(1))
            .andExpect(jsonPath("$.errors[0].field").value(parameter))
            .andExpect(jsonPath("$.data").doesNotExist())
            .andReturn();

    assertThat(result.getResponse().getContentAsString()).doesNotContain("abc");
    then(storeService).shouldHaveNoInteractions();
  }

  @Test
  @DisplayName("AC-5 / AC-6 / AC-7: city, locality and fulfilment bind into StoreQuery")
  void bindsFilterParameters() throws Exception {
    given(storeService.listStores(any(StoreQuery.class)))
        .willReturn(new PageImpl<StoreResponse>(List.of(), PageRequest.of(0, 20), 0));
    ArgumentCaptor<StoreQuery> captor = ArgumentCaptor.forClass(StoreQuery.class);

    mockMvc
        .perform(
            get(STORES)
                .param("city", "Gurugram")
                .param("locality", "Sector 29")
                .param("fulfilment", "PICKUP"))
        .andExpect(status().isOk());

    then(storeService).should().listStores(captor.capture());
    assertThat(captor.getValue())
        .isEqualTo(new StoreQuery("Gurugram", "Sector 29", Fulfilment.PICKUP, 0, 20));
  }

  static Stream<Arguments> badFilters() {
    String longLocality = "a".repeat(101);
    return Stream.of(
        Arguments.of("city", "<script>alert(1)</script>", "alert(1)"),
        Arguments.of("locality", longLocality, longLocality),
        Arguments.of("city", "", "<script>"),
        Arguments.of("city", "  ", "\"  \""),
        Arguments.of("fulfilment", "pickup", "pickup"));
  }

  @ParameterizedTest(name = "{0}=''{1}'' -> 400 naming {0}")
  @MethodSource("badFilters")
  @DisplayName("AC-10: bad filter values are 400 VALIDATION_FAILED naming the parameter")
  void rejectsBadFilters(String parameter, String value, String rejectedEcho) throws Exception {
    MvcResult result =
        mockMvc
            .perform(get(STORES).param(parameter, value))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
            .andExpect(jsonPath("$.detail").value("Request has invalid parameters."))
            .andExpect(jsonPath("$.errors[*].field").value(Matchers.hasItem(parameter)))
            .andExpect(jsonPath("$.data").doesNotExist())
            .andReturn();

    assertThat(result.getResponse().getContentAsString())
        .doesNotContain("<script>")
        .doesNotContain("script")
        .doesNotContain("pickup")
        .doesNotContain(rejectedEcho);
    then(storeService).shouldHaveNoInteractions();
  }

  @Test
  @DisplayName(
      "AC-7: nearby item has the 12 summary fields plus distanceKm (1 dp), no hidden fields,"
          + " no echo of the request coordinates")
  void nearbyItemHasExactFieldsAndNoCoordinatesEcho() throws Exception {
    NearbyStoreResponse sector29 =
        new NearbyStoreResponse(
            UUID.fromString("0193a8f2-6c1e-7b3a-9d2e-4f5a6b7c8d9f"),
            "Bake By – Sector 29",
            "bake-by-sector-29",
            "Shop 14, Main Market",
            null,
            "Sector 29",
            "Gurugram",
            "+91 124 5550 0101",
            true,
            true,
            new BigDecimal("28.468500"),
            new BigDecimal("77.063100"),
            new BigDecimal("3.7"));
    given(storeService.listNearbyStores(any(NearbyStoreQuery.class)))
        .willReturn(new PageImpl<>(List.of(sector29), PageRequest.of(0, 20), 1));
    List<String> nearbyFields =
        Stream.concat(SUMMARY_FIELDS.stream(), Stream.of("distanceKm")).toList();
    ArgumentCaptor<NearbyStoreQuery> captor = ArgumentCaptor.forClass(NearbyStoreQuery.class);

    MvcResult result =
        mockMvc
            .perform(
                get(STORES + "/nearby").param("latitude", "28.4595").param("longitude", "77.0266"))
            .andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.data.length()").value(1))
            .andExpect(jsonPath("$.data[0].length()").value(13))
            .andExpect(
                jsonPath("$.data[0].keys()")
                    .value(Matchers.containsInAnyOrder(nearbyFields.toArray())))
            .andExpect(jsonPath("$.data[0].distanceKm").isNumber())
            .andExpect(jsonPath("$.data[0].distanceKm").value(3.7))
            .andExpect(jsonPath("$.data[0].name").value("Bake By – Sector 29"))
            .andExpect(jsonPath("$.data[0].latitude").value(28.4685))
            .andExpect(jsonPath("$.data[0].longitude").value(77.0631))
            .andExpect(jsonPath("$.data[0].addressLine2").value(Matchers.nullValue()))
            .andExpect(jsonPath("$.page.number").value(0))
            .andExpect(jsonPath("$.page.size").value(20))
            .andExpect(jsonPath("$.page.totalElements").value(1))
            .andExpect(jsonPath("$.page.totalPages").value(1))
            .andReturn();

    String body = result.getResponse().getContentAsString();
    assertThat(body)
        .contains("\"distanceKm\":3.7")
        .doesNotContainPattern("\"distanceKm\":-?\\d+\\.\\d{2,}")
        .doesNotContain("28.4595")
        .doesNotContain("77.0266")
        .doesNotContain("radiusKm");
    assertThat(FORBIDDEN_FIELDS)
        .allSatisfy(name -> assertThat(body).doesNotContain("\"" + name + "\""));
    then(storeService).should().listNearbyStores(captor.capture());
    assertThat(captor.getValue())
        .isEqualTo(
            new NearbyStoreQuery(
                new BigDecimal("28.4595"),
                new BigDecimal("77.0266"),
                new BigDecimal("5"),
                null,
                0,
                20));
  }

  private static final String NEARBY = STORES + "/nearby";

  static Stream<Arguments> invalidNearbyInput() {
    return Stream.of(
        Arguments.of("latitude", "longitude=77.0266", "77.0266"),
        Arguments.of("longitude", "latitude=28.4595", "28.4595"),
        Arguments.of("latitude", "latitude=90.000001&longitude=77.0266", "90.000001"),
        Arguments.of("latitude", "latitude=-91&longitude=77.0266", "-91"),
        Arguments.of("longitude", "latitude=28.4595&longitude=180.5", "180.5"),
        Arguments.of("latitude", "latitude=abc&longitude=77.0266", "abc"),
        Arguments.of("latitude", "latitude=NaN&longitude=77.0266", "NaN"),
        Arguments.of("longitude", "latitude=28.4595&longitude=Infinity", "Infinity"),
        Arguments.of("latitude", "latitude=28.123456789&longitude=77.0266", "28.123456789"),
        Arguments.of("latitude", "latitude=1e3&longitude=77.0266", "1e3"),
        Arguments.of("radiusKm", "latitude=28.4595&longitude=77.0266&radiusKm=0", "\"0\""),
        Arguments.of("radiusKm", "latitude=28.4595&longitude=77.0266&radiusKm=-1", "-1"),
        Arguments.of("radiusKm", "latitude=28.4595&longitude=77.0266&radiusKm=25.001", "25.001"),
        Arguments.of("radiusKm", "latitude=28.4595&longitude=77.0266&radiusKm=1.2345", "1.2345"),
        Arguments.of(
            "fulfilment", "latitude=28.4595&longitude=77.0266&fulfilment=pickup", "pickup"),
        Arguments.of("size", "latitude=28.4595&longitude=77.0266&size=101", "101"),
        Arguments.of("page", "latitude=28.4595&longitude=77.0266&page=-1", "-1"));
  }

  @ParameterizedTest(name = "{1} -> 400 naming {0}")
  @MethodSource("invalidNearbyInput")
  @DisplayName(
      "AC-10: invalid nearby input is 400 VALIDATION_FAILED naming the parameter, no value echoed,"
          + " service never called")
  void nearbyRejectsInvalidInput(String field, String queryString, String rejectedText)
      throws Exception {
    MvcResult result =
        mockMvc
            .perform(get(NEARBY + "?" + queryString))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
            .andExpect(jsonPath("$.detail").value("Request has invalid parameters."))
            .andExpect(jsonPath("$.errors[*].field").value(Matchers.hasItem(field)))
            .andExpect(
                jsonPath("$.errors[0].keys()")
                    .value(Matchers.containsInAnyOrder("field", "message")))
            .andExpect(jsonPath("$.data").doesNotExist())
            .andReturn();

    assertThat(result.getResponse().getContentAsString())
        .doesNotContain(rejectedText)
        .doesNotContain("28.4595")
        .doesNotContain("77.0266")
        .doesNotContain("rejectedValue");
    then(storeService).shouldHaveNoInteractions();
  }

  @ParameterizedTest(name = "latitude={0}, longitude={1}, radiusKm={2} -> 200")
  @CsvSource({
    "90, 77.0266, 5",
    "-90, 77.0266, 5",
    "28.4595, 180, 5",
    "28.4595, -180, 5",
    "28.4595, 77.0266, 25",
    "28.4595, 77.0266, 0.001",
    "28.4595, 77.0266, 5e0"
  })
  @DisplayName("AC-11: inclusive coordinate bounds and radiusKm 25 / 0.001 are accepted with 200")
  void nearbyAcceptsBoundaryValues(String latitude, String longitude, String radiusKm)
      throws Exception {
    given(storeService.listNearbyStores(any(NearbyStoreQuery.class)))
        .willReturn(new PageImpl<NearbyStoreResponse>(List.of(), PageRequest.of(0, 20), 0));
    ArgumentCaptor<NearbyStoreQuery> captor = ArgumentCaptor.forClass(NearbyStoreQuery.class);

    mockMvc
        .perform(
            get(NEARBY)
                .param("latitude", latitude)
                .param("longitude", longitude)
                .param("radiusKm", radiusKm))
        .andExpect(status().isOk())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
        .andExpect(jsonPath("$.data").isArray())
        .andExpect(jsonPath("$.errors").doesNotExist());

    then(storeService).should().listNearbyStores(captor.capture());
    assertThat(captor.getValue())
        .isEqualTo(
            new NearbyStoreQuery(
                new BigDecimal(latitude),
                new BigDecimal(longitude),
                new BigDecimal(radiusKm),
                null,
                0,
                20));
  }
}
