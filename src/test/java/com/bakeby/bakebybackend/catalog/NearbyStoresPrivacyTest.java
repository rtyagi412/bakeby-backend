package com.bakeby.bakebybackend.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bakeby.bakebybackend.PostgresTestConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * AC-12 runs in its own class because it needs debug logging for the app's packages; putting the
 * property on {@link NearbyStoresFlowTest} would give every test there a separate context.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
@TestPropertySource(properties = "logging.level.com.bakeby.bakebybackend=DEBUG")
@ExtendWith(OutputCaptureExtension.class)
class NearbyStoresPrivacyTest {

  private static final String NEARBY = "/api/v1/stores/nearby";
  private static final String LATITUDE = "28.4595";
  private static final String LONGITUDE = "77.0266";
  private static final String COUNT_STORES = "SELECT count(*) FROM stores";
  private static final String COUNT_FLYWAY = "SELECT count(*) FROM flyway_schema_history";

  @Autowired private MockMvc mockMvc;

  @Autowired private JdbcTemplate jdbcTemplate;

  @Test
  @DisplayName(
      "AC-12: with debug logging, a 200 and a radiusKm=0 call log only key names, never the"
          + " coordinates, and add no rows")
  void coordinatesNeverLoggedOrStored(CapturedOutput output) throws Exception {
    Long storesBefore = jdbcTemplate.queryForObject(COUNT_STORES, Long.class);
    Long flywayBefore = jdbcTemplate.queryForObject(COUNT_FLYWAY, Long.class);

    mockMvc
        .perform(get(NEARBY).param("latitude", LATITUDE).param("longitude", LONGITUDE))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data[0].name").value("Bake By – Sector 29"));
    mockMvc
        .perform(
            get(NEARBY)
                .param("latitude", LATITUDE)
                .param("longitude", LONGITUDE)
                .param("radiusKm", "0"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

    assertThat(output.getAll())
        .contains(
            "Listed nearby stores: params=[latitude, longitude, radiusKm], page=0, size=20, count=1")
        .doesNotContain(LATITUDE)
        .doesNotContain(LONGITUDE);
    assertThat(jdbcTemplate.queryForObject(COUNT_STORES, Long.class)).isEqualTo(storesBefore);
    assertThat(jdbcTemplate.queryForObject(COUNT_FLYWAY, Long.class)).isEqualTo(flywayBefore);
  }
}
