package com.bakeby.bakebybackend.catalog.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import com.bakeby.bakebybackend.PostgresTestConfiguration;
import com.bakeby.bakebybackend.catalog.entity.Store;
import com.bakeby.bakebybackend.common.exception.ErrorCode;
import com.bakeby.bakebybackend.common.exception.ResourceNotFoundException;
import com.bakeby.bakebybackend.common.persistence.BaseEntity;
import com.bakeby.bakebybackend.common.persistence.BaseRepository;
import jakarta.persistence.GeneratedValue;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.Immutable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase.Replace;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;

// Default @DataJpaTest transaction: read-only tests, nothing is written.
@DataJpaTest
@AutoConfigureTestDatabase(replace = Replace.NONE)
@Import(PostgresTestConfiguration.class)
class StoreRepositoryTest {

  @Autowired private StoreRepository storeRepository;
  @Autowired private ApplicationContext context;

  @Test
  @DisplayName("AC-19: findAll returns the five seeded stores with UUIDv7 ids and seed values")
  void findAllReturnsTheFiveSeededStores() {
    List<Store> stores = storeRepository.findAll();

    assertThat(stores).hasSize(5);
    assertThat(stores)
        .allSatisfy(s -> {
          assertThat(s.getId()).isInstanceOf(UUID.class);
          assertThat(s.getId().version()).isEqualTo(7);
          assertThat(s.getCreatedAt()).isNotNull();
          assertThat(s.getUpdatedAt()).isNotNull();
          assertThat(s.getCity()).isEqualTo("Gurugram");
          assertThat(s.getState()).isEqualTo("Haryana");
          assertThat(s.getCountryCode()).isEqualTo("IN");
          assertThat(s.getTimezone()).isEqualTo("Asia/Kolkata");
          assertThat(s.isActive()).isTrue();
        });
    assertThat(stores)
        .extracting(
            Store::getSlug,
            Store::getCode,
            Store::getName,
            Store::getLocality,
            Store::getAddressLine1,
            Store::getAddressLine2,
            Store::getPostalCode,
            Store::getPhone,
            Store::getEmail,
            Store::getLatitude,
            Store::getLongitude,
            Store::isSupportsPickup,
            Store::isSupportsDelivery,
            Store::getOpenedOn)
        .containsExactlyInAnyOrder(
            tuple(
                "bake-by-sector-29",
                "BB-GGN-001",
                "Bake By – Sector 29",
                "Sector 29",
                "Shop 14, Main Market",
                null,
                "122001",
                "+91 124 5550 0101",
                "sector29@bakeby.example",
                new BigDecimal("28.468500"),
                new BigDecimal("77.063100"),
                true,
                true,
                LocalDate.of(2022, 3, 15)),
            tuple(
                "bake-by-cyber-city",
                "BB-GGN-002",
                "Bake By – Cyber City",
                "Cyber City",
                "Unit G-07, Tower B",
                "DLF Cyber City",
                "122002",
                "+91 124 5550 0102",
                "cybercity@bakeby.example",
                new BigDecimal("28.495000"),
                new BigDecimal("77.089000"),
                true,
                true,
                LocalDate.of(2022, 11, 1)),
            tuple(
                "bake-by-golf-course-road",
                "BB-GGN-003",
                "Bake By – Golf Course Road",
                "Golf Course Road",
                "Shop 3, Ground Floor, Galleria Plaza",
                null,
                "122011",
                "+91 124 5550 0103",
                "golfcourseroad@bakeby.example",
                new BigDecimal("28.447500"),
                new BigDecimal("77.098500"),
                true,
                true,
                LocalDate.of(2023, 4, 10)),
            tuple(
                "bake-by-sector-56",
                "BB-GGN-004",
                "Bake By – Sector 56",
                "Sector 56",
                "Shop 21, HUDA Market",
                null,
                "122011",
                "+91 124 5550 0104",
                "sector56@bakeby.example",
                new BigDecimal("28.423500"),
                new BigDecimal("77.100000"),
                true,
                false,
                LocalDate.of(2024, 1, 20)),
            tuple(
                "bake-by-sohna-road",
                "BB-GGN-005",
                "Bake By – Sohna Road",
                "Sohna Road",
                "Plot 9, Service Lane",
                null,
                "122018",
                "+91 124 5550 0105",
                "sohnaroad@bakeby.example",
                new BigDecimal("28.411000"),
                new BigDecimal("77.042000"),
                false,
                true,
                LocalDate.of(2024, 9, 5)));
  }

  @Test
  @DisplayName("AC-19: getRequired returns a seeded store and throws 404 for a random UUID")
  void getRequiredReturnsStoreOrThrows() {
    Store seeded =
        storeRepository.findAll().stream()
            .filter(s -> s.getCode().equals("BB-GGN-004"))
            .findFirst()
            .orElseThrow();

    Store found = storeRepository.getRequired(seeded.getId(), "Store");
    assertThat(found).isSameAs(seeded);
    assertThat(found.getSlug()).isEqualTo("bake-by-sector-56");

    UUID missingId = UUID.randomUUID();
    assertThatThrownBy(() -> storeRepository.getRequired(missingId, "Store"))
        .isInstanceOfSatisfying(
            ResourceNotFoundException.class,
            e -> {
              assertThat(e.getCode()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
              assertThat(e.getMessage()).contains("Store").contains(missingId.toString());
            });
  }

  @Test
  @DisplayName(
      "AC-19: classes live in the expected packages; Store is @Immutable, has no setters and no"
          + " equals/hashCode/toString")
  void packagesAndNoEqualsHashCodeToString() throws Exception {
    String root = "com.bakeby.bakebybackend.";
    assertThat(Store.class.getPackageName()).isEqualTo(root + "catalog.entity");
    assertThat(StoreRepository.class.getPackageName()).isEqualTo(root + "catalog.repository");
    assertThat(BaseEntity.class.getPackageName()).isEqualTo(root + "common.persistence");
    assertThat(BaseRepository.class.getPackageName()).isEqualTo(root + "common.persistence");
    assertThat(ResourceNotFoundException.class.getPackageName())
        .isEqualTo(root + "common.exception");
    assertThat(ErrorCode.class.getPackageName()).isEqualTo(root + "common.exception");

    assertThat(declaredMethodNames(Store.class)).doesNotContain("equals", "hashCode", "toString");
    assertThat(declaredMethodNames(BaseEntity.class))
        .doesNotContain("equals", "hashCode", "toString");
    assertThat(declaredMethodNames(Store.class)).noneMatch(n -> n.startsWith("set"));
    assertThat(declaredMethodNames(BaseEntity.class)).noneMatch(n -> n.startsWith("set"));
    assertThat(Store.class.isAnnotationPresent(Immutable.class)).isTrue();

    Field id = BaseEntity.class.getDeclaredField("id");
    assertThat(id.getType()).isEqualTo(UUID.class);
    assertThat(id.isAnnotationPresent(GeneratedValue.class)).isFalse();

    assertThat(context.getBeansOfType(BaseRepository.class).values())
        .hasSize(1)
        .allMatch(StoreRepository.class::isInstance);
    assertThat(context.getBeanNamesForType(StoreRepository.class)).hasSize(1);
  }

  private static List<String> declaredMethodNames(Class<?> type) {
    return Arrays.stream(type.getDeclaredMethods()).map(Method::getName).toList();
  }
}
