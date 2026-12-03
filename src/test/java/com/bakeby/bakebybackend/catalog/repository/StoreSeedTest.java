package com.bakeby.bakebybackend.catalog.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bakeby.bakebybackend.PostgresTestConfiguration;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase.Replace;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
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
      "SELECT code, name, slug, description, phone, email, address_line_1, address_line_2,"
          + " locality, city, state, postal_code, country_code, latitude, longitude, timezone,"
          + " supports_pickup, supports_delivery, is_active, opened_on"
          + " FROM stores ORDER BY code";

  private static final String INSERT_STORE =
      "INSERT INTO stores (code, name, slug, phone, address_line_1, locality, city, state,"
          + " postal_code, latitude, longitude) VALUES (?, 'Duplicate', ?, '+91 124 0000 0000',"
          + " '1 Test Road', 'Test Locality', 'Gurugram', 'Haryana', '122001', 28.4, 77.0)";

  @Autowired private JdbcTemplate jdbc;
  @Autowired private Environment environment;

  @AfterEach
  void deleteOwnRows() {
    jdbc.update("DELETE FROM stores WHERE code LIKE 'TST-%' OR slug LIKE 'tst-%'");
  }

  @Test
  @DisplayName(
      "AC-15: Flyway applied exactly V001, V010, V011 and V012, all successfully, under validate")
  void flywayAppliedSchemaAndSeed() {
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "SELECT version, script, success FROM flyway_schema_history"
                + " WHERE version IS NOT NULL ORDER BY installed_rank");

    assertThat(rows).extracting(r -> r.get("version")).containsExactly("001", "010", "011", "012");
    assertThat(rows)
        .extracting(r -> r.get("script"))
        .containsExactly(
            "V001__create_stores.sql",
            "V010__seed_stores.sql",
            "V011__recreate_stores.sql",
            "V012__seed_stores.sql");
    assertThat(rows).extracting(r -> r.get("success")).containsExactly(true, true, true, true);
    assertThat(environment.getProperty("spring.jpa.hibernate.ddl-auto")).isEqualTo("validate");
  }

  @Test
  @DisplayName("AC-18: the seed holds exactly the five Gurugram stores of the spec and V012")
  void seedHoldsTheFiveGurugramStores() {
    List<List<Object>> rows =
        jdbc.query(
            SELECT_STORES,
            (rs, i) ->
                Arrays.asList(
                    rs.getString("code"),
                    rs.getString("name"),
                    rs.getString("slug"),
                    rs.getString("description"),
                    rs.getString("phone"),
                    rs.getString("email"),
                    rs.getString("address_line_1"),
                    rs.getString("address_line_2"),
                    rs.getString("locality"),
                    rs.getString("city"),
                    rs.getString("state"),
                    rs.getString("postal_code"),
                    rs.getString("country_code"),
                    rs.getBigDecimal("latitude"),
                    rs.getBigDecimal("longitude"),
                    rs.getString("timezone"),
                    rs.getBoolean("supports_pickup"),
                    rs.getBoolean("supports_delivery"),
                    rs.getBoolean("is_active"),
                    rs.getObject("opened_on", LocalDate.class)));

    assertThat(rows)
        .containsExactly(
            Arrays.asList(
                "BB-GGN-001",
                "Bake By – Sector 29",
                "bake-by-sector-29",
                "Flagship bakery and cafe near the Sector 29 market.",
                "+91 124 5550 0101",
                "sector29@bakeby.example",
                "Shop 14, Main Market",
                null,
                "Sector 29",
                "Gurugram",
                "Haryana",
                "122001",
                "IN",
                new BigDecimal("28.468500"),
                new BigDecimal("77.063100"),
                "Asia/Kolkata",
                true,
                true,
                true,
                LocalDate.of(2022, 3, 15)),
            Arrays.asList(
                "BB-GGN-002",
                "Bake By – Cyber City",
                "bake-by-cyber-city",
                "Grab-and-go counter for breakfast, coffee and office orders.",
                "+91 124 5550 0102",
                "cybercity@bakeby.example",
                "Unit G-07, Tower B",
                "DLF Cyber City",
                "Cyber City",
                "Gurugram",
                "Haryana",
                "122002",
                "IN",
                new BigDecimal("28.495000"),
                new BigDecimal("77.089000"),
                "Asia/Kolkata",
                true,
                true,
                true,
                LocalDate.of(2022, 11, 1)),
            Arrays.asList(
                "BB-GGN-003",
                "Bake By – Golf Course Road",
                "bake-by-golf-course-road",
                "Patisserie known for celebration cakes and entremets.",
                "+91 124 5550 0103",
                "golfcourseroad@bakeby.example",
                "Shop 3, Ground Floor, Galleria Plaza",
                null,
                "Golf Course Road",
                "Gurugram",
                "Haryana",
                "122011",
                "IN",
                new BigDecimal("28.447500"),
                new BigDecimal("77.098500"),
                "Asia/Kolkata",
                true,
                true,
                true,
                LocalDate.of(2023, 4, 10)),
            Arrays.asList(
                "BB-GGN-004",
                "Bake By – Sector 56",
                "bake-by-sector-56",
                "Neighbourhood pickup counter for breads and daily bakes.",
                "+91 124 5550 0104",
                "sector56@bakeby.example",
                "Shop 21, HUDA Market",
                null,
                "Sector 56",
                "Gurugram",
                "Haryana",
                "122011",
                "IN",
                new BigDecimal("28.423500"),
                new BigDecimal("77.100000"),
                "Asia/Kolkata",
                true,
                false,
                true,
                LocalDate.of(2024, 1, 20)),
            Arrays.asList(
                "BB-GGN-005",
                "Bake By – Sohna Road",
                "bake-by-sohna-road",
                "Delivery-only kitchen serving south Gurugram.",
                "+91 124 5550 0105",
                "sohnaroad@bakeby.example",
                "Plot 9, Service Lane",
                null,
                "Sohna Road",
                "Gurugram",
                "Haryana",
                "122018",
                "IN",
                new BigDecimal("28.411000"),
                new BigDecimal("77.042000"),
                "Asia/Kolkata",
                false,
                true,
                true,
                LocalDate.of(2024, 9, 5)));
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM stores WHERE uuid_extract_version(id) = 7"
                    + " AND created_at IS NOT NULL AND updated_at IS NOT NULL",
                Integer.class))
        .isEqualTo(5);
  }

  @Test
  @DisplayName("AC-18: a duplicate slug or code is rejected and the seed is untouched")
  void duplicateSlugAndCodeAreRejected() {
    assertThatThrownBy(() -> jdbc.update(INSERT_STORE, "TST-DUP-SLUG", "bake-by-sector-29"))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("uq_stores_slug");
    assertThatThrownBy(() -> jdbc.update(INSERT_STORE, "BB-GGN-001", "tst-dup-code"))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("uq_stores_code");

    assertThat(jdbc.queryForObject("SELECT count(*) FROM stores", Integer.class)).isEqualTo(5);
    assertThat(
            jdbc.queryForObject(
                "SELECT name FROM stores WHERE slug = 'bake-by-sector-29'", String.class))
        .isEqualTo("Bake By – Sector 29");
    assertThat(
            jdbc.queryForObject("SELECT slug FROM stores WHERE code = 'BB-GGN-001'", String.class))
        .isEqualTo("bake-by-sector-29");
  }
}
