package com.bakeby.bakebybackend.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bakeby.bakebybackend.PostgresTestConfiguration;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class NearbyStoresFlowTest {

  private static final String NEARBY = "/api/v1/stores/nearby";
  private static final String LATITUDE = "28.4595";
  private static final String LONGITUDE = "77.0266";

  private static final String SECTOR_29 = "Bake By – Sector 29";
  private static final String SOHNA_ROAD = "Bake By – Sohna Road";
  private static final String GOLF_COURSE_ROAD = "Bake By – Golf Course Road";
  private static final String CYBER_CITY = "Bake By – Cyber City";
  private static final String SECTOR_56 = "Bake By – Sector 56";

  @Autowired private MockMvc mockMvc;

  private static MockHttpServletRequestBuilder nearbyFromExamplePoint() {
    return get(NEARBY).param("latitude", LATITUDE).param("longitude", LONGITUDE);
  }

  @Test
  @DisplayName("AC-1: no token, no radiusKm -> 200 JSON, only Sector 29 at 3.7 km, page {0,20,1,1}")
  void defaultRadiusReturnsSector29Only() throws Exception {
    mockMvc
        .perform(nearbyFromExamplePoint())
        .andExpect(status().isOk())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
        .andExpect(jsonPath("$.data.length()").value(1))
        .andExpect(jsonPath("$.data[0].name").value(SECTOR_29))
        .andExpect(jsonPath("$.data[0].slug").value("bake-by-sector-29"))
        .andExpect(jsonPath("$.data[0].distanceKm").value(3.7))
        .andExpect(jsonPath("$.page.number").value(0))
        .andExpect(jsonPath("$.page.size").value(20))
        .andExpect(jsonPath("$.page.totalElements").value(1))
        .andExpect(jsonPath("$.page.totalPages").value(1));
  }

  @Test
  @DisplayName("AC-2: radiusKm=25 -> all 5 stores nearest first with distanceKm 3.7..8.2")
  void radius25ListsAllFiveNearestFirst() throws Exception {
    mockMvc
        .perform(nearbyFromExamplePoint().param("radiusKm", "25"))
        .andExpect(status().isOk())
        .andExpect(
            jsonPath("$.data[*].name")
                .value(
                    Matchers.contains(
                        SECTOR_29, SOHNA_ROAD, GOLF_COURSE_ROAD, CYBER_CITY, SECTOR_56)))
        .andExpect(
            jsonPath("$.data[*].distanceKm").value(Matchers.contains(3.7, 5.6, 7.2, 7.3, 8.2)))
        .andExpect(jsonPath("$.page.totalElements").value(5))
        .andExpect(jsonPath("$.page.totalPages").value(1));
  }

  @Test
  @DisplayName(
      "AC-3: radiusKm=6 -> Sector 29 and Sohna Road; radiusKm=2.5 and Mumbai point -> empty 200")
  void smallerRadiusAndFarPointNarrowTheResult() throws Exception {
    mockMvc
        .perform(nearbyFromExamplePoint().param("radiusKm", "6"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data[*].name").value(Matchers.contains(SECTOR_29, SOHNA_ROAD)))
        .andExpect(jsonPath("$.data[*].distanceKm").value(Matchers.contains(3.7, 5.6)))
        .andExpect(jsonPath("$.page.totalElements").value(2));

    mockMvc
        .perform(nearbyFromExamplePoint().param("radiusKm", "2.5"))
        .andExpect(status().isOk())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
        .andExpect(jsonPath("$.data").isArray())
        .andExpect(jsonPath("$.data").isEmpty())
        .andExpect(jsonPath("$.page.number").value(0))
        .andExpect(jsonPath("$.page.size").value(20))
        .andExpect(jsonPath("$.page.totalElements").value(0))
        .andExpect(jsonPath("$.page.totalPages").value(0));

    mockMvc
        .perform(
            get(NEARBY)
                .param("latitude", "19.0760")
                .param("longitude", "72.8777")
                .param("radiusKm", "25"))
        .andExpect(status().isOk())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
        .andExpect(jsonPath("$.data").isArray())
        .andExpect(jsonPath("$.data").isEmpty())
        .andExpect(jsonPath("$.page.number").value(0))
        .andExpect(jsonPath("$.page.size").value(20))
        .andExpect(jsonPath("$.page.totalElements").value(0))
        .andExpect(jsonPath("$.page.totalPages").value(0));
  }

  @Test
  @DisplayName(
      "AC-8: fulfilment=PICKUP drops Sohna Road, DELIVERY drops Sector 56, both in distance order")
  void fulfilmentFilterKeepsDistanceOrder() throws Exception {
    mockMvc
        .perform(nearbyFromExamplePoint().param("radiusKm", "25").param("fulfilment", "PICKUP"))
        .andExpect(status().isOk())
        .andExpect(
            jsonPath("$.data[*].name")
                .value(Matchers.contains(SECTOR_29, GOLF_COURSE_ROAD, CYBER_CITY, SECTOR_56)))
        .andExpect(
            jsonPath("$.data[*].supportsPickup").value(Matchers.everyItem(Matchers.is(true))))
        .andExpect(jsonPath("$.page.totalElements").value(4));

    mockMvc
        .perform(nearbyFromExamplePoint().param("radiusKm", "25").param("fulfilment", "DELIVERY"))
        .andExpect(status().isOk())
        .andExpect(
            jsonPath("$.data[*].name")
                .value(Matchers.contains(SECTOR_29, SOHNA_ROAD, GOLF_COURSE_ROAD, CYBER_CITY)))
        .andExpect(
            jsonPath("$.data[*].supportsDelivery").value(Matchers.everyItem(Matchers.is(true))))
        .andExpect(jsonPath("$.page.totalElements").value(4));
  }

  @Test
  @DisplayName("AC-9: size=2 pages through the 5 nearby stores; a page past the end is empty")
  void pagesThroughNearbyStores() throws Exception {
    mockMvc
        .perform(nearbyFromExamplePoint().param("radiusKm", "25").param("size", "2"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data[*].name").value(Matchers.contains(SECTOR_29, SOHNA_ROAD)))
        .andExpect(jsonPath("$.page.number").value(0))
        .andExpect(jsonPath("$.page.size").value(2))
        .andExpect(jsonPath("$.page.totalElements").value(5))
        .andExpect(jsonPath("$.page.totalPages").value(3));

    mockMvc
        .perform(
            nearbyFromExamplePoint().param("radiusKm", "25").param("page", "2").param("size", "2"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data[*].name").value(Matchers.contains(SECTOR_56)))
        .andExpect(jsonPath("$.data[0].distanceKm").value(8.2))
        .andExpect(jsonPath("$.page.number").value(2))
        .andExpect(jsonPath("$.page.size").value(2))
        .andExpect(jsonPath("$.page.totalElements").value(5));

    mockMvc
        .perform(nearbyFromExamplePoint().param("radiusKm", "25").param("page", "5"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data").isArray())
        .andExpect(jsonPath("$.data").isEmpty())
        .andExpect(jsonPath("$.page.number").value(5))
        .andExpect(jsonPath("$.page.totalElements").value(5));
  }

  @Test
  @DisplayName("AC-14: city=Mumbai&locality=Nowhere are ignored; body equals the AC-1 body")
  void cityAndLocalityAreIgnored() throws Exception {
    String withoutFilters =
        mockMvc
            .perform(nearbyFromExamplePoint())
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();

    String withFilters =
        mockMvc
            .perform(nearbyFromExamplePoint().param("city", "Mumbai").param("locality", "Nowhere"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data[0].name").value(SECTOR_29))
            .andReturn()
            .getResponse()
            .getContentAsString();

    assertThat(withFilters).isEqualTo(withoutFilters).contains(SECTOR_29);
  }

  @Test
  @DisplayName(
      "AC-13: no token, GET nearby and GET stores are 200; POST nearby is 401 UNAUTHENTICATED")
  void nearbyIsPublicGetOnly() throws Exception {
    mockMvc
        .perform(nearbyFromExamplePoint())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.length()").value(1));

    mockMvc
        .perform(get("/api/v1/stores"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.length()").value(5));

    mockMvc
        .perform(post(NEARBY).param("latitude", LATITUDE).param("longitude", LONGITUDE))
        .andExpect(status().isUnauthorized())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
        .andExpect(jsonPath("$.status").value(401))
        .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
        .andExpect(jsonPath("$.data").doesNotExist());
  }

  @Test
  @DisplayName("AC-10: radiusKm=0 end to end -> 400 VALIDATION_FAILED naming radiusKm, no echo")
  void rejectsZeroRadiusEndToEnd() throws Exception {
    String body =
        mockMvc
            .perform(nearbyFromExamplePoint().param("radiusKm", "0"))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
            .andExpect(jsonPath("$.detail").value("Request has invalid parameters."))
            .andExpect(jsonPath("$.errors.length()").value(1))
            .andExpect(jsonPath("$.errors[0].field").value("radiusKm"))
            .andExpect(jsonPath("$.data").doesNotExist())
            .andReturn()
            .getResponse()
            .getContentAsString();

    assertThat(body).doesNotContain(LATITUDE).doesNotContain(LONGITUDE).doesNotContain("\"0\"");
  }
}
