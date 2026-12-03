package com.bakeby.bakebybackend.catalog.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.bakeby.bakebybackend.PostgresTestConfiguration;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase.Replace;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@DataJpaTest
@AutoConfigureTestDatabase(replace = Replace.NONE)
@Import(PostgresTestConfiguration.class)
// Test rows are inserted with JdbcTemplate (Store is @Immutable) and committed, so the native
// query sees them; @AfterEach deletes them.
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class StoreNearbyQueryTest {

  private static final BigDecimal LATITUDE = new BigDecimal("28.4595");
  private static final BigDecimal LONGITUDE = new BigDecimal("77.0266");
  private static final BigDecimal RADIUS_25 = new BigDecimal("25");
  private static final PageRequest FIRST_PAGE = PageRequest.of(0, 20);

  private static final String INSERT_STORE =
      "INSERT INTO stores (code, name, slug, phone, address_line_1, locality, city, state,"
          + " postal_code, latitude, longitude, is_active) VALUES (?, ?, ?, '+91 124 0000 0000',"
          + " '1 Test Road', 'Test Locality', 'Gurugram', 'Haryana', '122001', ?, ?, ?)";

  @Autowired private StoreRepository storeRepository;
  @Autowired private JdbcTemplate jdbc;

  @AfterEach
  void deleteOwnRows() {
    jdbc.update("DELETE FROM stores WHERE code LIKE 'TST-%' OR slug LIKE 'tst-%'");
  }

  @Test
  @DisplayName(
      "AC-4: the radius edge is inclusive on the unrounded distance (3.705 -> none, 3.706 ->"
          + " Sector 29 at 3.7)")
  void radiusEdgeIsInclusiveOnUnroundedDistance() {
    Page<StoreDistance> justShort =
        storeRepository.findNearby(
            LATITUDE, LONGITUDE, new BigDecimal("3.705"), false, false, FIRST_PAGE);
    Page<StoreDistance> justOver =
        storeRepository.findNearby(
            LATITUDE, LONGITUDE, new BigDecimal("3.706"), false, false, FIRST_PAGE);

    assertThat(justShort.getContent()).isEmpty();
    assertThat(justShort.getTotalElements()).isZero();
    assertThat(codesOf(justOver)).containsExactly("BB-GGN-001");
    assertThat(justOver.getContent())
        .extracting(StoreDistance::getDistanceKm)
        .containsExactly(new BigDecimal("3.7"));
    assertThat(justOver.getTotalElements()).isEqualTo(1);
  }

  @Test
  @DisplayName("AC-5: two active stores at the same coordinates are ordered by name, TST A first")
  void equalDistancesAreOrderedByName() {
    // "TST B" is inserted first so its UUIDv7 id is smaller: an id tie-break would put it first.
    jdbc.update(
        INSERT_STORE,
        "TST-B",
        "TST B",
        "tst-b",
        new BigDecimal("28.100000"),
        new BigDecimal("76.500000"),
        true);
    jdbc.update(
        INSERT_STORE,
        "TST-A",
        "TST A",
        "tst-a",
        new BigDecimal("28.100000"),
        new BigDecimal("76.500000"),
        true);

    Page<StoreDistance> page =
        storeRepository.findNearby(
            new BigDecimal("28.1005"),
            new BigDecimal("76.5005"),
            BigDecimal.ONE,
            false,
            false,
            FIRST_PAGE);

    assertThat(codesOf(page)).containsExactly("TST-A", "TST-B");
    assertThat(page.getContent())
        .extracting(StoreDistance::getDistanceKm)
        .containsExactly(new BigDecimal("0.1"), new BigDecimal("0.1"));
    assertThat(page.getTotalElements()).isEqualTo(2);
  }

  @Test
  @DisplayName("AC-6: an inactive store at exactly the point is excluded; radius 25 -> 5 stores")
  void inactiveStoreAtThePointIsExcluded() {
    jdbc.update(
        INSERT_STORE, "TST-INACTIVE", "TST Inactive", "tst-inactive", LATITUDE, LONGITUDE, false);

    Page<StoreDistance> page =
        storeRepository.findNearby(LATITUDE, LONGITUDE, RADIUS_25, false, false, FIRST_PAGE);

    assertThat(codesOf(page))
        .containsExactly("BB-GGN-001", "BB-GGN-005", "BB-GGN-003", "BB-GGN-002", "BB-GGN-004");
    assertThat(page.getTotalElements()).isEqualTo(5);
  }

  @Test
  @DisplayName(
      "AC-2 (support): seed stores come nearest first with distanceKm 3.7, 5.6, 7.2, 7.3, 8.2")
  void ordersSeedByDistanceWithRoundedKm() {
    Page<StoreDistance> page =
        storeRepository.findNearby(LATITUDE, LONGITUDE, RADIUS_25, false, false, FIRST_PAGE);

    Map<UUID, String> codes = allCodesById();
    assertThat(page.getContent())
        .extracting(d -> codes.get(d.getId()), StoreDistance::getDistanceKm)
        .containsExactly(
            tuple("BB-GGN-001", new BigDecimal("3.7")),
            tuple("BB-GGN-005", new BigDecimal("5.6")),
            tuple("BB-GGN-003", new BigDecimal("7.2")),
            tuple("BB-GGN-002", new BigDecimal("7.3")),
            tuple("BB-GGN-004", new BigDecimal("8.2")));
    assertThat(page.getTotalElements()).isEqualTo(5);
    assertThat(page.getTotalPages()).isEqualTo(1);
  }

  @Test
  @DisplayName(
      "AC-8/AC-9 (support): pickupOnly drops Sohna Road, deliveryOnly drops Sector 56, page 1 of"
          + " size 2 has 2 rows of 5")
  void fulfilmentFlagsAndPagingCount() {
    Page<StoreDistance> pickup =
        storeRepository.findNearby(LATITUDE, LONGITUDE, RADIUS_25, true, false, FIRST_PAGE);
    Page<StoreDistance> delivery =
        storeRepository.findNearby(LATITUDE, LONGITUDE, RADIUS_25, false, true, FIRST_PAGE);
    Page<StoreDistance> secondPage =
        storeRepository.findNearby(
            LATITUDE, LONGITUDE, RADIUS_25, false, false, PageRequest.of(1, 2));

    assertThat(codesOf(pickup))
        .containsExactly("BB-GGN-001", "BB-GGN-003", "BB-GGN-002", "BB-GGN-004");
    assertThat(pickup.getTotalElements()).isEqualTo(4);
    assertThat(codesOf(delivery))
        .containsExactly("BB-GGN-001", "BB-GGN-005", "BB-GGN-003", "BB-GGN-002");
    assertThat(delivery.getTotalElements()).isEqualTo(4);
    assertThat(codesOf(secondPage)).containsExactly("BB-GGN-003", "BB-GGN-002");
    assertThat(secondPage.getTotalElements()).isEqualTo(5);
    assertThat(secondPage.getTotalPages()).isEqualTo(3);
  }

  private List<String> codesOf(Page<StoreDistance> page) {
    Map<UUID, String> codes = allCodesById();
    return page.getContent().stream().map(d -> codes.get(d.getId())).toList();
  }

  private Map<UUID, String> allCodesById() {
    return jdbc
        .query(
            "SELECT id, code FROM stores",
            (rs, i) -> Map.entry(rs.getObject("id", UUID.class), rs.getString("code")))
        .stream()
        .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
  }
}
