package com.bakeby.bakebybackend.catalog.dto;

/** How a customer receives an order from a store. */
public enum Fulfilment {
  /** The customer collects the order at the store. */
  PICKUP,
  /** The store delivers the order to the customer. */
  DELIVERY
}
