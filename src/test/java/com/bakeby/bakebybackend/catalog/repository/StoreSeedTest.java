package com.bakeby.bakebybackend.catalog.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bakeby.bakebybackend.PostgresTestConfiguration;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase.Replace;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@DataJpaTest
@AutoConfigureTestDatabase(replace = Replace.NONE)
@Import(PostgresTestConfiguration.class)
// A failed INSERT aborts a Postgres transaction, so these tests run without one.
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class StoreSeedTest {

  private static final String SELECT_STORES =
      "SELECT slug, name, address_line_1, address_line_2, city, state, postal_code, phone,"
          + " latitude, longitude, pickup_enabled, delivery_enabled, active"
          + " FROM stores WHERE slug LIKE 'bakeby-%' ORDER BY slug";

  @Autowired private JdbcTemplate jdbc;

  @Test
  @DisplayName("AC-1: Flyway applied exactly V001 and V010, both successfully")
  void flywayAppliedBothMigrations() {
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "SELECT version, success FROM flyway_schema_history WHERE version IS NOT NULL"
                + " ORDER BY installed_rank");

    assertThat(rows).extracting(r -> r.get("version")).containsExactly("001", "010");
    assertThat(rows).extracting(r -> r.get("success")).containsExactly(true, true);
  }

  @Test
  @DisplayName("AC-6: seed holds exactly the three stores of the spec table")
  void seedMatchesTheSpecTable() {
    assertThat(jdbc.queryForObject("SELECT count(*) FROM stores", Integer.class)).isEqualTo(3);

    List<Map<String, Object>> rows = jdbc.queryForList(SELECT_STORES);

    assertThat(rows).hasSize(3);
    assertStore(
        rows.get(0),
        "bakeby-bandra",
        "Bakeby Bandra",
        "24, Hill Road",
        null,
        "Mumbai",
        "Maharashtra",
        "400050",
        "+91 22 5550 0102",
        "19.059600",
        "72.829500",
        true,
        false);
    assertStore(
        rows.get(1),
        "bakeby-connaught-place",
        "Bakeby Connaught Place",
        "8, Block F, Connaught Place",
        null,
        "New Delhi",
        "Delhi",
        "110001",
        "+91 11 5550 0103",
        null,
        null,
        false,
        true);
    assertStore(
        rows.get(2),
        "bakeby-indiranagar",
        "Bakeby Indiranagar",
        "12, 100 Feet Road",
        "Indiranagar",
        "Bengaluru",
        "Karnataka",
        "560038",
        "+91 80 5550 0101",
        "12.978400",
        "77.640800",
        true,
        true);

    assertThat(rows).extracting(r -> r.get("slug")).doesNotHaveDuplicates();
    assertThat(rows)
        .extracting(r -> (String) r.get("slug"))
        .allMatch(s -> s.equals(s.toLowerCase()));
    assertThat(rows).extracting(r -> r.get("address_line_2")).filteredOn(v -> v != null).hasSize(1);
    assertThat(rows).extracting(r -> r.get("active")).containsOnly(true);
  }

  @Test
  @DisplayName("AC-4: a second store with slug bakeby-bandra is rejected and seed is untouched")
  void duplicateSlugIsRejected() {
    assertThatThrownBy(() ->
            jdbc.update(
                "INSERT INTO stores (name, slug, phone, address_line_1, city, state,"
                    + " postal_code) VALUES ('Dup', 'bakeby-bandra', '123', '1 Road', 'C',"
                    + " 'S', '560001')"))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("uq_stores_slug");

    assertThat(jdbc.queryForObject("SELECT count(*) FROM stores", Integer.class)).isEqualTo(3);
    assertThat(
            jdbc.queryForObject(
                "SELECT name FROM stores WHERE slug = 'bakeby-bandra'", String.class))
        .isEqualTo("Bakeby Bandra");
  }

  private static void assertStore(
      Map<String, Object> row,
      String slug,
      String name,
      String line1,
      String line2,
      String city,
      String state,
      String postalCode,
      String phone,
      String latitude,
      String longitude,
      boolean pickup,
      boolean delivery) {
    assertThat(row.get("slug")).isEqualTo(slug);
    assertThat(row.get("name")).isEqualTo(name);
    assertThat(row.get("address_line_1")).isEqualTo(line1);
    assertThat(row.get("address_line_2")).isEqualTo(line2);
    assertThat(row.get("city")).isEqualTo(city);
    assertThat(row.get("state")).isEqualTo(state);
    assertThat(row.get("postal_code")).isEqualTo(postalCode);
    assertThat(row.get("phone")).isEqualTo(phone);
    assertThat(row.get("latitude")).isEqualTo(latitude == null ? null : new BigDecimal(latitude));
    assertThat(row.get("longitude"))
        .isEqualTo(longitude == null ? null : new BigDecimal(longitude));
    assertThat(row.get("pickup_enabled")).isEqualTo(pickup);
    assertThat(row.get("delivery_enabled")).isEqualTo(delivery);
    assertThat(row.get("active")).isEqualTo(true);
  }
}
