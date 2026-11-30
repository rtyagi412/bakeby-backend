package com.bakeby.bakebybackend.catalog.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bakeby.bakebybackend.PostgresTestConfiguration;
import com.bakeby.bakebybackend.catalog.entity.Store;
import com.bakeby.bakebybackend.common.exception.ErrorCode;
import com.bakeby.bakebybackend.common.exception.ResourceNotFoundException;
import com.bakeby.bakebybackend.common.persistence.BaseEntity;
import com.bakeby.bakebybackend.common.persistence.BaseRepository;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase.Replace;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;

// Default @DataJpaTest transaction: every row saved here is rolled back.
@DataJpaTest
@AutoConfigureTestDatabase(replace = Replace.NONE)
@Import(PostgresTestConfiguration.class)
class StoreRepositoryTest {

  @Autowired private StoreRepository storeRepository;
  @Autowired private TestEntityManager entityManager;
  @Autowired private ApplicationContext context;

  @Test
  @DisplayName("AC-7: findAll returns the three seeded stores with the seed values")
  void findAllReturnsTheThreeSeededStores() {
    Map<String, Store> bySlug =
        storeRepository.findAll().stream()
            .collect(Collectors.toMap(Store::getSlug, Function.identity()));

    assertThat(bySlug)
        .containsOnlyKeys("bakeby-indiranagar", "bakeby-bandra", "bakeby-connaught-place");

    assertStore(
        bySlug.get("bakeby-indiranagar"),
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
    assertStore(
        bySlug.get("bakeby-bandra"),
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
        bySlug.get("bakeby-connaught-place"),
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
  }

  @Test
  @DisplayName(
      "AC-9: classes live in the expected packages and Store has no equals/hashCode/toString")
  void classesLiveInTheExpectedPackagesAndStoreHasNoEqualsHashCodeToString() {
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

    assertThat(context.getBeansOfType(BaseRepository.class).values())
        .hasSize(1)
        .allMatch(StoreRepository.class::isInstance);
    assertThat(context.getBeanNamesForType(StoreRepository.class)).hasSize(1);
  }

  @Test
  @DisplayName("AC-10: save assigns id and timestamps; update moves updatedAt, not createdAt")
  void savingSetsIdAndTimestampsAndUpdateMovesUpdatedAt() throws Exception {
    Store saved = storeRepository.saveAndFlush(newStore("bakeby-test-timestamps"));

    assertThat(saved.getId()).isNotNull();
    assertThat(saved.getCreatedAt()).isNotNull();
    assertThat(saved.getUpdatedAt()).isNotNull();
    assertThat(saved.getUpdatedAt()).isAfterOrEqualTo(saved.getCreatedAt());
    var createdAt = saved.getCreatedAt();

    Thread.sleep(20);
    saved.setName("Renamed Test Store");
    storeRepository.flush();
    entityManager.clear();

    Store reloaded = storeRepository.findById(saved.getId()).orElseThrow();
    assertThat(reloaded.getName()).isEqualTo("Renamed Test Store");
    assertThat(reloaded.getUpdatedAt()).isAfter(reloaded.getCreatedAt());
    assertThat(reloaded.getCreatedAt()).isEqualTo(createdAt);
  }

  @Test
  @DisplayName("AC-11: getRequired returns a seeded store and throws for a missing id")
  void getRequiredReturnsStoreOrThrows() {
    Store seeded =
        storeRepository.findAll().stream()
            .filter(s -> s.getSlug().equals("bakeby-bandra"))
            .findFirst()
            .orElseThrow();

    assertThat(storeRepository.getRequired(seeded.getId(), "Store")).isSameAs(seeded);

    long missingId = 999_999L;
    assertThatThrownBy(() -> storeRepository.getRequired(missingId, "Store"))
        .isInstanceOfSatisfying(
            ResourceNotFoundException.class,
            e -> {
              assertThat(e.getCode()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
              assertThat(e.getMessage()).contains("Store").contains("999999");
            });
  }

  private static List<String> declaredMethodNames(Class<?> type) {
    return Arrays.stream(type.getDeclaredMethods()).map(Method::getName).toList();
  }

  private static Store newStore(String slug) throws Exception {
    var constructor = Store.class.getDeclaredConstructor();
    constructor.setAccessible(true);
    Store store = constructor.newInstance();
    store.setName("Test Store");
    store.setSlug(slug);
    store.setPhone("+91 00 5550 0000");
    store.setAddressLine1("1 Test Road");
    store.setCity("Testville");
    store.setState("Testland");
    store.setPostalCode("123456");
    return store;
  }

  private static void assertStore(
      Store store,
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
    assertThat(store.getId()).isNotNull();
    assertThat(store.getName()).isEqualTo(name);
    assertThat(store.getAddressLine1()).isEqualTo(line1);
    assertThat(store.getAddressLine2()).isEqualTo(line2);
    assertThat(store.getCity()).isEqualTo(city);
    assertThat(store.getState()).isEqualTo(state);
    assertThat(store.getPostalCode()).isEqualTo(postalCode);
    assertThat(store.getPhone()).isEqualTo(phone);
    if (latitude == null) {
      assertThat(store.getLatitude()).isNull();
      assertThat(store.getLongitude()).isNull();
    } else {
      assertThat(store.getLatitude()).isEqualByComparingTo(new BigDecimal(latitude));
      assertThat(store.getLongitude()).isEqualByComparingTo(new BigDecimal(longitude));
    }
    assertThat(store.isPickupEnabled()).isEqualTo(pickup);
    assertThat(store.isDeliveryEnabled()).isEqualTo(delivery);
    assertThat(store.isActive()).isTrue();
    assertThat(store.getCreatedAt()).isNotNull();
    assertThat(store.getUpdatedAt()).isNotNull();
  }
}
