package com.bakeby.bakebybackend.catalog.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.bakeby.bakebybackend.PostgresTestConfiguration;
import com.bakeby.bakebybackend.catalog.dto.Fulfilment;
import com.bakeby.bakebybackend.catalog.dto.StoreQuery;
import com.bakeby.bakebybackend.catalog.dto.StoreResponse;
import com.bakeby.bakebybackend.catalog.mapper.StoreMapperImpl;
import com.bakeby.bakebybackend.catalog.service.StoreService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase.Replace;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Runs the filters through {@link StoreService#listStores}, so the specification composition under
 * test is exactly the one the service builds. Every test also has an inactive Gurugram / Sector 29
 * store (pickup and delivery) that matches each filter; it is rolled back with the test
 * transaction. Dropping {@code isActive()} from the service makes these tests fail.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = Replace.NONE)
@Import({PostgresTestConfiguration.class, StoreService.class, StoreMapperImpl.class})
class StoreSpecificationsTest {

  private static final String INACTIVE_NAME = "Bake By – Closed Sector 29";

  @Autowired private StoreService storeService;
  @Autowired private JdbcTemplate jdbcTemplate;

  @BeforeEach
  void insertInactiveGurugramStore() {
    jdbcTemplate.update(
        """
        INSERT INTO stores (code, name, slug, phone, address_line_1, locality, city, state,
                            postal_code, latitude, longitude, supports_pickup, supports_delivery,
                            is_active)
        VALUES ('BB-GGN-099', ?, 'bake-by-closed-sector-29', '+91 124 5550 0199',
                'Shop 99, Main Market', 'Sector 29', 'Gurugram', 'Haryana', '122001',
                28.468500, 77.063100, TRUE, TRUE, FALSE)
        """,
        INACTIVE_NAME);
  }

  @Test
  @DisplayName("AC-4: city=Gurugram -> 5 stores; the inactive Gurugram store is absent")
  void excludesInactiveStores() {
    Integer gurugramRows =
        jdbcTemplate.queryForObject(
            "SELECT count(*) FROM stores WHERE city = 'Gurugram'", Integer.class);

    Page<StoreResponse> page = storeService.listStores(query("Gurugram", null, null));

    assertThat(gurugramRows).isEqualTo(6);
    assertThat(page.getTotalElements()).isEqualTo(5);
    assertThat(page.getContent()).hasSize(5);
    assertThat(page.getContent()).extracting(StoreResponse::name).doesNotContain(INACTIVE_NAME);
  }

  @Test
  @DisplayName("AC-4: no filters -> only the 5 active stores")
  void excludesInactiveStoresWithoutFilters() {
    Page<StoreResponse> page = storeService.listStores(query(null, null, null));

    assertThat(page.getTotalElements()).isEqualTo(5);
    assertThat(page.getContent()).extracting(StoreResponse::name).doesNotContain(INACTIVE_NAME);
  }

  @Test
  @DisplayName("AC-5: city matches exactly ignoring case: gurugram -> 5, Mumbai -> 0, Guru -> 0")
  void cityMatchesExactlyIgnoringCase() {
    Page<StoreResponse> lower = storeService.listStores(query("gurugram", null, null));
    Page<StoreResponse> upper = storeService.listStores(query("GURUGRAM", null, null));
    Page<StoreResponse> mumbai = storeService.listStores(query("Mumbai", null, null));
    Page<StoreResponse> partial = storeService.listStores(query("Guru", null, null));

    assertThat(lower.getTotalElements()).isEqualTo(5);
    assertThat(lower.getContent())
        .extracting(StoreResponse::city)
        .hasSize(5)
        .containsOnly("Gurugram");
    assertThat(upper.getTotalElements()).isEqualTo(5);
    assertThat(mumbai.getContent()).isEmpty();
    assertThat(mumbai.getTotalElements()).isZero();
    assertThat(mumbai.getTotalPages()).isZero();
    assertThat(partial.getContent()).isEmpty();
    assertThat(partial.getTotalElements()).isZero();
  }

  @Test
  @DisplayName("AC-6: locality=sector 29 -> exactly Bake By – Sector 29")
  void localityMatchesExactlyIgnoringCase() {
    Page<StoreResponse> page = storeService.listStores(query(null, "sector 29", null));
    Page<StoreResponse> partial = storeService.listStores(query(null, "Sector", null));

    assertThat(page.getTotalElements()).isEqualTo(1);
    assertThat(page.getContent())
        .extracting(StoreResponse::name)
        .containsExactly("Bake By – Sector 29");
    assertThat(partial.getTotalElements()).isZero();
  }

  @Test
  @DisplayName("AC-7: PICKUP -> 4 without Sohna Road; DELIVERY -> 4 without Sector 56")
  void fulfilmentFilters() {
    Page<StoreResponse> pickup = storeService.listStores(query(null, null, Fulfilment.PICKUP));
    Page<StoreResponse> delivery = storeService.listStores(query(null, null, Fulfilment.DELIVERY));

    assertThat(pickup.getTotalElements()).isEqualTo(4);
    assertThat(pickup.getContent())
        .extracting(StoreResponse::name)
        .containsExactly(
            "Bake By – Cyber City",
            "Bake By – Golf Course Road",
            "Bake By – Sector 29",
            "Bake By – Sector 56");
    assertThat(pickup.getContent()).allMatch(StoreResponse::supportsPickup);
    assertThat(delivery.getTotalElements()).isEqualTo(4);
    assertThat(delivery.getContent())
        .extracting(StoreResponse::name)
        .containsExactly(
            "Bake By – Cyber City",
            "Bake By – Golf Course Road",
            "Bake By – Sector 29",
            "Bake By – Sohna Road");
    assertThat(delivery.getContent()).allMatch(StoreResponse::supportsDelivery);
  }

  @Test
  @DisplayName("AC-8: Gurugram + Sector 56 + DELIVERY -> empty (filters combine with AND)")
  void filtersCombineWithAnd() {
    Page<StoreResponse> none =
        storeService.listStores(query("Gurugram", "Sector 56", Fulfilment.DELIVERY));
    Page<StoreResponse> one =
        storeService.listStores(query("Gurugram", "Sector 56", Fulfilment.PICKUP));

    assertThat(none.getContent()).isEmpty();
    assertThat(none.getTotalElements()).isZero();
    assertThat(one.getContent())
        .extracting(StoreResponse::name)
        .containsExactly("Bake By – Sector 56");
  }

  private static StoreQuery query(String city, String locality, Fulfilment fulfilment) {
    return new StoreQuery(city, locality, fulfilment, null, null);
  }
}
