package com.bakeby.bakebybackend.catalog.entity;

import com.bakeby.bakebybackend.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "stores")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Store extends BaseEntity {

  @Column(name = "name", length = 120, nullable = false)
  private String name;

  @Column(name = "slug", length = 120, nullable = false)
  private String slug;

  @Column(name = "phone", length = 20, nullable = false)
  private String phone;

  @Column(name = "address_line_1", length = 255, nullable = false)
  private String addressLine1;

  @Column(name = "address_line_2", length = 255)
  private String addressLine2;

  @Column(name = "city", length = 100, nullable = false)
  private String city;

  @Column(name = "state", length = 100, nullable = false)
  private String state;

  @Column(name = "postal_code", length = 10, nullable = false)
  private String postalCode;

  @Column(name = "latitude", precision = 9, scale = 6)
  private BigDecimal latitude;

  @Column(name = "longitude", precision = 9, scale = 6)
  private BigDecimal longitude;

  @Column(name = "pickup_enabled", nullable = false)
  private boolean pickupEnabled = true;

  @Column(name = "delivery_enabled", nullable = false)
  private boolean deliveryEnabled = true;

  @Column(name = "active", nullable = false)
  private boolean active = true;
}
