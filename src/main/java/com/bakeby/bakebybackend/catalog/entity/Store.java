package com.bakeby.bakebybackend.catalog.entity;

import com.bakeby.bakebybackend.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** A Bake By store. Read-only: rows come from Flyway seed migrations. */
@Entity
@Table(name = "stores")
@Immutable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Store extends BaseEntity {

  @Column(name = "code", length = 30, nullable = false)
  private String code;

  @Column(name = "name", length = 150, nullable = false)
  private String name;

  @Column(name = "slug", length = 150, nullable = false)
  private String slug;

  @Column(name = "description", columnDefinition = "TEXT")
  private String description;

  @Column(name = "phone", length = 20, nullable = false)
  private String phone;

  @Column(name = "email", length = 255)
  private String email;

  @Column(name = "address_line_1", length = 255, nullable = false)
  private String addressLine1;

  @Column(name = "address_line_2", length = 255)
  private String addressLine2;

  @Column(name = "locality", length = 100, nullable = false)
  private String locality;

  @Column(name = "city", length = 100, nullable = false)
  private String city;

  @Column(name = "state", length = 100, nullable = false)
  private String state;

  @Column(name = "postal_code", length = 6, nullable = false)
  private String postalCode;

  @Column(name = "country_code", length = 2, nullable = false, columnDefinition = "CHAR(2)")
  @JdbcTypeCode(SqlTypes.CHAR)
  private String countryCode;

  @Column(name = "latitude", precision = 9, scale = 6, nullable = false)
  private BigDecimal latitude;

  @Column(name = "longitude", precision = 9, scale = 6, nullable = false)
  private BigDecimal longitude;

  @Column(name = "timezone", length = 50, nullable = false)
  private String timezone;

  @Column(name = "supports_pickup", nullable = false)
  private boolean supportsPickup;

  @Column(name = "supports_delivery", nullable = false)
  private boolean supportsDelivery;

  @Column(name = "is_active", nullable = false)
  private boolean active;

  @Column(name = "opened_on")
  private LocalDate openedOn;
}
