package com.bakeby.bakebybackend.catalog.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bakeby.bakebybackend.PostgresTestConfiguration;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@DataJpaTest
@AutoConfigureTestDatabase(replace = Replace.NONE)
@Import(PostgresTestConfiguration.class)
// A failed INSERT aborts a Postgres transaction, so tests run without one and clean up themselves.
// Every row a test inserts has a code starting with TST-.
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class StoresSchemaTest {

  private static final String INSERT_STORE =
      "INSERT INTO stores (code, name, slug, phone, address_line_1, locality, city, state,"
          + " postal_code, country_code, latitude, longitude)"
          + " VALUES (?, ?, ?, '+91 124 0000 0000', '1 Test Road', 'Test Locality', 'Gurugram',"
          + " 'Haryana', ?, ?, ?, ?)";

  private static final BigDecimal LAT = new BigDecimal("28.400000");
  private static final BigDecimal LON = new BigDecimal("77.000000");

  @Autowired private JdbcTemplate jdbc;

  @AfterEach
  void deleteOwnRows() {
    jdbc.update("DELETE FROM stores WHERE code LIKE 'TST-%'");
  }

  private void insert(
      String code,
      String name,
      String slug,
      String postalCode,
      String countryCode,
      BigDecimal latitude,
      BigDecimal longitude) {
    jdbc.update(INSERT_STORE, code, name, slug, postalCode, countryCode, latitude, longitude);
  }

  private void insertValid(String code, String slug, BigDecimal latitude, BigDecimal longitude) {
    insert(code, "Test Store", slug, "122001", "IN", latitude, longitude);
  }

  private static String str(Object o) {
    return o == null ? "-" : o.toString();
  }

  private int countByCode(String code) {
    return jdbc.queryForObject("SELECT count(*) FROM stores WHERE code = ?", Integer.class, code);
  }

  @Test
  @DisplayName("AC-16: stores has exactly the 23 columns of V011 with types, nullability, defaults")
  void hasExactlyTheExpectedColumns() {
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "SELECT column_name, data_type, character_maximum_length, numeric_precision,"
                + " numeric_scale, is_nullable, column_default, is_identity"
                + " FROM information_schema.columns"
                + " WHERE table_schema = current_schema() AND table_name = 'stores'"
                + " ORDER BY ordinal_position");

    Map<String, String> actual = new LinkedHashMap<>();
    for (Map<String, Object> r : rows) {
      actual.put(
          (String) r.get("column_name"),
          String.join(
              "|",
              str(r.get("data_type")),
              str(r.get("character_maximum_length")),
              str(r.get("numeric_precision")),
              str(r.get("numeric_scale")),
              str(r.get("is_nullable")),
              str(r.get("column_default")),
              str(r.get("is_identity"))));
    }

    Map<String, String> expected = new LinkedHashMap<>();
    expected.put("id", "uuid|-|-|-|NO|uuidv7()|NO");
    expected.put("code", "character varying|30|-|-|NO|-|NO");
    expected.put("name", "character varying|150|-|-|NO|-|NO");
    expected.put("slug", "character varying|150|-|-|NO|-|NO");
    expected.put("description", "text|-|-|-|YES|-|NO");
    expected.put("phone", "character varying|20|-|-|NO|-|NO");
    expected.put("email", "character varying|255|-|-|YES|-|NO");
    expected.put("address_line_1", "character varying|255|-|-|NO|-|NO");
    expected.put("address_line_2", "character varying|255|-|-|YES|-|NO");
    expected.put("locality", "character varying|100|-|-|NO|-|NO");
    expected.put("city", "character varying|100|-|-|NO|-|NO");
    expected.put("state", "character varying|100|-|-|NO|-|NO");
    expected.put("postal_code", "character varying|6|-|-|NO|-|NO");
    expected.put("country_code", "character|2|-|-|NO|'IN'::bpchar|NO");
    expected.put("latitude", "numeric|-|9|6|NO|-|NO");
    expected.put("longitude", "numeric|-|9|6|NO|-|NO");
    expected.put("timezone", "character varying|50|-|-|NO|'Asia/Kolkata'::character varying|NO");
    expected.put("supports_pickup", "boolean|-|-|-|NO|true|NO");
    expected.put("supports_delivery", "boolean|-|-|-|NO|true|NO");
    expected.put("is_active", "boolean|-|-|-|NO|true|NO");
    expected.put("opened_on", "date|-|-|-|YES|-|NO");
    expected.put("created_at", "timestamp with time zone|-|-|-|NO|now()|NO");
    expected.put("updated_at", "timestamp with time zone|-|-|-|NO|now()|NO");

    assertThat(actual).containsExactlyEntriesOf(expected);
  }

  @Test
  @DisplayName("AC-16: the named constraints and the three indexes exist, and nothing else")
  void hasNamedConstraintsAndIndexes() {
    Map<String, String> constraints = new LinkedHashMap<>();
    jdbc.query(
        "SELECT conname, contype FROM pg_constraint"
            + " WHERE conrelid = 'stores'::regclass AND contype <> 'n'",
        rs -> {
          constraints.put(rs.getString("conname"), rs.getString("contype"));
        });
    Map<String, String> indexes = new LinkedHashMap<>();
    jdbc.query(
        "SELECT indexname, indexdef FROM pg_indexes WHERE tablename = 'stores'"
            + " AND schemaname = current_schema()",
        rs -> {
          indexes.put(rs.getString("indexname"), rs.getString("indexdef"));
        });

    assertThat(constraints)
        .containsOnly(
            Map.entry("pk_stores", "p"),
            Map.entry("uq_stores_code", "u"),
            Map.entry("uq_stores_slug", "u"),
            Map.entry("ck_stores_name_not_blank", "c"),
            Map.entry("ck_stores_code_format", "c"),
            Map.entry("ck_stores_slug_format", "c"),
            Map.entry("ck_stores_postal_code", "c"),
            Map.entry("ck_stores_country_code", "c"),
            Map.entry("ck_stores_latitude", "c"),
            Map.entry("ck_stores_longitude", "c"));

    assertThat(indexes)
        .containsOnlyKeys(
            "pk_stores",
            "uq_stores_code",
            "uq_stores_slug",
            "idx_stores_active_city",
            "idx_stores_active_locality",
            "idx_stores_postal_code");
    assertThat(indexes.get("idx_stores_active_city"))
        .contains("lower((city)::text)")
        .contains("WHERE (is_active = true)");
    assertThat(indexes.get("idx_stores_active_locality"))
        .contains("lower((locality)::text)")
        .contains("WHERE (is_active = true)");
    assertThat(indexes.get("idx_stores_postal_code"))
        .contains("(postal_code)")
        .doesNotContain("WHERE");
  }

  @Test
  @DisplayName("AC-17: an insert of only the required columns gets every default")
  void appliesDefaults() {
    jdbc.update(
        "INSERT INTO stores (code, name, slug, phone, address_line_1, locality, city, state,"
            + " postal_code, latitude, longitude) VALUES ('TST-DEFAULTS', 'Defaults', 'tst-defaults',"
            + " '+91 124 0000 0000', '1 Test Road', 'Test Locality', 'Gurugram', 'Haryana',"
            + " '122001', 28.4, 77.0)");

    Map<String, Object> row =
        jdbc.queryForMap(
            "SELECT id, uuid_extract_version(id) AS id_version, country_code, timezone,"
                + " supports_pickup, supports_delivery, is_active, created_at, updated_at,"
                + " abs(extract(epoch FROM now() - created_at)) < 60 AS created_recently,"
                + " description, email, address_line_2, opened_on"
                + " FROM stores WHERE code = 'TST-DEFAULTS'");

    assertThat(row.get("id")).isNotNull();
    assertThat(row.get("id_version")).isEqualTo(7);
    assertThat(row.get("country_code")).isEqualTo("IN");
    assertThat(row.get("timezone")).isEqualTo("Asia/Kolkata");
    assertThat(row.get("supports_pickup")).isEqualTo(true);
    assertThat(row.get("supports_delivery")).isEqualTo(true);
    assertThat(row.get("is_active")).isEqualTo(true);
    assertThat(row.get("created_at")).isNotNull();
    assertThat(row.get("updated_at")).isNotNull();
    assertThat(row.get("created_recently")).isEqualTo(true);
    assertThat(row.get("description")).isNull();
    assertThat(row.get("email")).isNull();
    assertThat(row.get("address_line_2")).isNull();
    assertThat(row.get("opened_on")).isNull();
  }

  @Test
  @DisplayName("AC-17: each check constraint rejects a bad row; ±90/±180 boundaries are accepted")
  void checkConstraintsRejectBadRows() {
    assertThatThrownBy(() -> insert("TST-1", "Test", "Tst-Upper", "122001", "IN", LAT, LON))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("ck_stores_slug_format");
    assertThatThrownBy(() -> insert("bb-ggn-9", "Test", "tst-lower-code", "122001", "IN", LAT, LON))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("ck_stores_code_format");
    assertThatThrownBy(() -> insert("TST-2", "Test", "tst-postal", "12345", "IN", LAT, LON))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("ck_stores_postal_code");
    assertThatThrownBy(() -> insert("TST-3", "Test", "tst-country", "122001", "US", LAT, LON))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("ck_stores_country_code");
    assertThatThrownBy(() -> insert("TST-4", "   ", "tst-blank-name", "122001", "IN", LAT, LON))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("ck_stores_name_not_blank");
    assertThatThrownBy(() -> insertValid("TST-5", "tst-lat-91", new BigDecimal("91"), LON))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("ck_stores_latitude");
    assertThatThrownBy(() -> insertValid("TST-6", "tst-lat-low", new BigDecimal("-90.000001"), LON))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("ck_stores_latitude");
    assertThatThrownBy(() -> insertValid("TST-7", "tst-lon-181", LAT, new BigDecimal("181")))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("ck_stores_longitude");
    assertThatThrownBy(
            () -> insertValid("TST-8", "tst-lon-low", LAT, new BigDecimal("-180.000001")))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("ck_stores_longitude");
    assertThatThrownBy(() ->
            jdbc.update(
                "INSERT INTO stores (code, name, slug, phone, address_line_1, locality, city,"
                    + " state, postal_code, latitude, longitude) VALUES ('TST-9', 'Test',"
                    + " 'tst-null-phone', NULL, '1 Road', 'L', 'C', 'S', '122001', 1, 1)"))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("null value in column \"phone\"");
    assertThat(jdbc.queryForObject("SELECT count(*) FROM stores", Integer.class)).isEqualTo(5);

    assertThatCode(
            () -> {
              insertValid("TST-MAX", "tst-max", new BigDecimal("90"), new BigDecimal("180"));
              insertValid("TST-MIN", "tst-min", new BigDecimal("-90"), new BigDecimal("-180"));
            })
        .doesNotThrowAnyException();
    assertThat(countByCode("TST-MAX")).isEqualTo(1);
    assertThat(countByCode("TST-MIN")).isEqualTo(1);
  }
}
