package com.bakeby.bakebybackend.catalog;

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

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class StoreListFlowTest {

  private static final String STORES = "/api/v1/stores";

  @Autowired private MockMvc mockMvc;

  @Test
  @DisplayName("AC-1: no token, no params -> 200 JSON with the 5 seed stores and page {0,20,5,1}")
  void listsAllFiveActiveStoresWithoutToken() throws Exception {
    mockMvc
        .perform(get(STORES))
        .andExpect(status().isOk())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
        .andExpect(jsonPath("$.data.length()").value(5))
        .andExpect(jsonPath("$.page.number").value(0))
        .andExpect(jsonPath("$.page.size").value(20))
        .andExpect(jsonPath("$.page.totalElements").value(5))
        .andExpect(jsonPath("$.page.totalPages").value(1))
        .andExpect(jsonPath("$.page.length()").value(4));
  }

  @Test
  @DisplayName("AC-2: stores are sorted by name in the exact spec order")
  void sortsByName() throws Exception {
    mockMvc
        .perform(get(STORES))
        .andExpect(status().isOk())
        .andExpect(
            jsonPath("$.data[*].name")
                .value(
                    Matchers.contains(
                        "Bake By – Cyber City",
                        "Bake By – Golf Course Road",
                        "Bake By – Sector 29",
                        "Bake By – Sector 56",
                        "Bake By – Sohna Road")));
  }

  @Test
  @DisplayName("AC-3 (seed values): Cyber City item carries the seeded summary values")
  void cyberCityItemHasSeedValues() throws Exception {
    mockMvc
        .perform(get(STORES))
        .andExpect(status().isOk())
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
        .andExpect(jsonPath("$.data[0].length()").value(12))
        .andExpect(jsonPath("$.data[1].addressLine2").value(Matchers.nullValue()))
        .andExpect(jsonPath("$.data[1].length()").value(12));
  }

  @Test
  @DisplayName("AC-9: size=2 pages through the 5 stores; page past the end is empty")
  void pagesThroughResults() throws Exception {
    mockMvc
        .perform(get(STORES).param("size", "2"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.length()").value(2))
        .andExpect(jsonPath("$.page.number").value(0))
        .andExpect(jsonPath("$.page.size").value(2))
        .andExpect(jsonPath("$.page.totalElements").value(5))
        .andExpect(jsonPath("$.page.totalPages").value(3));

    mockMvc
        .perform(get(STORES).param("page", "2").param("size", "2"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.length()").value(1))
        .andExpect(jsonPath("$.data[0].name").value("Bake By – Sohna Road"))
        .andExpect(jsonPath("$.page.number").value(2))
        .andExpect(jsonPath("$.page.size").value(2));

    mockMvc
        .perform(get(STORES).param("page", "5"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data").isArray())
        .andExpect(jsonPath("$.data").isEmpty())
        .andExpect(jsonPath("$.page.number").value(5))
        .andExpect(jsonPath("$.page.totalElements").value(5));
  }

  @Test
  @DisplayName("AC-5: city=Mumbai -> 200 with empty data and page {0,20,0,0}")
  void emptyFilterResultIs200() throws Exception {
    mockMvc
        .perform(get(STORES).param("city", "Mumbai"))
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
  @DisplayName("AC-11 (end to end): size=101 -> 400 VALIDATION_FAILED naming size")
  void rejectsOversizedPageEndToEnd() throws Exception {
    mockMvc
        .perform(get(STORES).param("size", "101"))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.errors[0].field").value("size"));
  }

  @Test
  @DisplayName("AC-12: GET stores is 200; POST stores and an unknown route are 401 UNAUTHENTICATED")
  void postAndOtherRoutesAre401() throws Exception {
    mockMvc.perform(get(STORES)).andExpect(status().isOk());

    mockMvc
        .perform(post(STORES))
        .andExpect(status().isUnauthorized())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
        .andExpect(jsonPath("$.status").value(401))
        .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

    mockMvc
        .perform(get("/api/v1/unknown"))
        .andExpect(status().isUnauthorized())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
        .andExpect(jsonPath("$.status").value(401))
        .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
  }
}
