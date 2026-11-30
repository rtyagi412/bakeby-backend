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
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class StoresSchemaTest {

  private static final String INSERT_STORE =
      "INSERT INTO stores (name, slug, phone, address_line_1, city, state, postal_code,"
          + " latitude, longitude) VALUES ('Test', ?, '+91 00 0000 0000', '1 Road', 'City',"
          + " 'State', '560001', ?, ?)";

  @Autowired private JdbcTemplate jdbc;

  @AfterEach
  void deleteOwnRows() {
    jdbc.update(
        "DELETE FROM stores WHERE slug IN ('lat-high','lat-low','lon-high','lon-low',"
            + "'lat-max','lat-min','defaults','n1','n2','n3','Bakeby-Test','bakeby-test')");
  }

  private void insert(String slug, BigDecimal latitude, BigDecimal longitude) {
    jdbc.update(INSERT_STORE, slug, latitude, longitude);
  }

  @Test
  @DisplayName("AC-2: stores has exactly the 16 specified columns")
  void hasExactlyTheExpectedColumns() {
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "SELECT column_name, data_type, character_maximum_length, numeric_precision,"
                + " numeric_scale, is_nullable, column_default, is_identity,"
                + " identity_generation FROM information_schema.columns"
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
              str(r.get("is_identity")),
              str(r.get("identity_generation"))));
    }

    Map<String, String> expected = new LinkedHashMap<>();
    expected.put("id", "bigint|-|64|0|NO|-|YES|ALWAYS");
    expected.put("name", "character varying|120|-|-|NO|-|NO|-");
    expected.put("slug", "character varying|120|-|-|NO|-|NO|-");
    expected.put("phone", "character varying|20|-|-|NO|-|NO|-");
    expected.put("address_line_1", "character varying|255|-|-|NO|-|NO|-");
    expected.put("address_line_2", "character varying|255|-|-|YES|-|NO|-");
    expected.put("city", "character varying|100|-|-|NO|-|NO|-");
    expected.put("state", "character varying|100|-|-|NO|-|NO|-");
    expected.put("postal_code", "character varying|10|-|-|NO|-|NO|-");
    expected.put("latitude", "numeric|-|9|6|YES|-|NO|-");
    expected.put("longitude", "numeric|-|9|6|YES|-|NO|-");
    expected.put("pickup_enabled", "boolean|-|-|-|NO|true|NO|-");
    expected.put("delivery_enabled", "boolean|-|-|-|NO|true|NO|-");
    expected.put("active", "boolean|-|-|-|NO|true|NO|-");
    expected.put("created_at", "timestamp with time zone|-|-|-|NO|now()|NO|-");
    expected.put("updated_at", "timestamp with time zone|-|-|-|NO|now()|NO|-");

    assertThat(actual).containsExactlyEntriesOf(expected);
  }

  private static String str(Object o) {
    return o == null ? "-" : o.toString();
  }

  @Test
  @DisplayName("AC-3: named constraints exist and only the pk and slug indexes exist")
  void hasNamedConstraintsAndNoExtraIndex() {
    List<String> constraints =
        jdbc.queryForList(
            "SELECT conname FROM pg_constraint WHERE conrelid = 'stores'::regclass AND contype <> 'n'",
            String.class);
    List<String> indexes =
        jdbc.queryForList(
            "SELECT indexname FROM pg_indexes WHERE tablename = 'stores'"
                + " AND schemaname = current_schema()",
            String.class);

    assertThat(constraints)
        .containsExactlyInAnyOrder(
            "pk_stores",
            "uq_stores_slug",
            "ck_stores_slug_lowercase",
            "ck_stores_latitude",
            "ck_stores_longitude");
    assertThat(indexes).containsExactlyInAnyOrder("pk_stores", "uq_stores_slug");
  }

  @Test
  @DisplayName("AC-5: out-of-range coordinates are rejected, boundary values accepted")
  void rejectsOutOfRangeCoordinatesAndAcceptsBoundaries() {
    assertThatThrownBy(() -> insert("lat-high", new BigDecimal("90.000001"), null))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("ck_stores_latitude");
    assertThatThrownBy(() -> insert("lat-low", new BigDecimal("-90.000001"), null))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("ck_stores_latitude");
    assertThatThrownBy(() -> insert("lon-high", null, new BigDecimal("180.000001")))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("ck_stores_longitude");
    assertThatThrownBy(() -> insert("lon-low", null, new BigDecimal("-180.000001")))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("ck_stores_longitude");

    assertThatCode(
            () -> {
              insert("lat-max", new BigDecimal("90"), new BigDecimal("180"));
              insert("lat-min", new BigDecimal("-90"), new BigDecimal("-180"));
            })
        .doesNotThrowAnyException();
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM stores WHERE slug IN ('lat-max','lat-min')", Integer.class))
        .isEqualTo(2);
  }

  @Test
  @DisplayName("AC-8: defaults apply to omitted columns and NOT NULL columns reject null")
  void appliesDefaultsAndRejectsNulls() {
    jdbc.update(
        "INSERT INTO stores (name, slug, phone, address_line_1, city, state, postal_code)"
            + " VALUES ('N', 'defaults', '123', '1 Road', 'C', 'S', '560001')");

    Map<String, Object> row =
        jdbc.queryForMap(
            "SELECT pickup_enabled, delivery_enabled, active, created_at, updated_at,"
                + " latitude, longitude, address_line_2 FROM stores WHERE slug = 'defaults'");
    assertThat(row.get("pickup_enabled")).isEqualTo(true);
    assertThat(row.get("delivery_enabled")).isEqualTo(true);
    assertThat(row.get("active")).isEqualTo(true);
    assertThat(row.get("created_at")).isNotNull();
    assertThat(row.get("updated_at")).isNotNull();
    assertThat(row.get("latitude")).isNull();
    assertThat(row.get("longitude")).isNull();
    assertThat(row.get("address_line_2")).isNull();

    assertThatThrownBy(() ->
            jdbc.update(
                "INSERT INTO stores (name, slug, phone, address_line_1, city, state,"
                    + " postal_code) VALUES (NULL, 'n1', '123', '1', 'C', 'S', '1')"))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("null value in column \"name\"");
    assertThatThrownBy(() ->
            jdbc.update(
                "INSERT INTO stores (name, slug, phone, address_line_1, city, state,"
                    + " postal_code) VALUES ('N', 'n2', NULL, '1', 'C', 'S', '1')"))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("null value in column \"phone\"");
    assertThatThrownBy(() ->
            jdbc.update(
                "INSERT INTO stores (name, slug, phone, address_line_1, city, state,"
                    + " postal_code) VALUES ('N', 'n3', '123', '1', 'C', 'S', NULL)"))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("null value in column \"postal_code\"");
  }

  @Test
  @DisplayName("AC-15: uppercase slug is rejected, lowercase slug accepted")
  void rejectsUppercaseSlug() {
    assertThatThrownBy(() -> insert("Bakeby-Test", null, null))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("ck_stores_slug_lowercase");

    assertThatCode(() -> insert("bakeby-test", null, null)).doesNotThrowAnyException();
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM stores WHERE slug = 'bakeby-test'", Integer.class))
        .isEqualTo(1);
  }
}
