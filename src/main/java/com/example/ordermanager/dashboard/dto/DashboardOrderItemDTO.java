package com.example.ordermanager.dashboard.dto;

/** Minimal item row used to build dashboard product and quantity summaries. */
public class DashboardOrderItemDTO {
  private final Long orderId;
  private final String productName;
  private final Integer quantity;

  /** Creates a minimal order-item projection for a dashboard summary. */
  public DashboardOrderItemDTO(Long orderId, String productName, Integer quantity) {
    this.orderId = orderId;
    this.productName = productName;
    this.quantity = quantity;
  }

  /** Returns the parent order ID used to group the batch result. */
  public Long getOrderId() {
    return orderId;
  }

  /** Returns the stored product name shown in dashboard summaries. */
  public String getProductName() {
    return productName;
  }

  /** Returns the item quantity shown in dashboard summaries. */
  public Integer getQuantity() {
    return quantity;
  }
}
