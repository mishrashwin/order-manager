package com.example.ordermanager.dashboard.dto;

import com.example.ordermanager.order.entity.OrderStatus;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

/** Read model containing only order data rendered or used by the dashboard. */
public class DashboardOrderDTO {
  private final Long id;
  private final String customerName;
  private final String productName;
  private final Integer quantity;
  private final Double totalAmount;
  private final String poOrderNo;
  private final OrderStatus status;
  private final LocalDate orderDate;
  private final LocalDate deliveryDate;
  private final String orderNote;
  private List<DashboardOrderItemDTO> items = List.of();

  /** Creates a projection from the scalar values selected by the dashboard repository query. */
  public DashboardOrderDTO(Long id, String customerName, String productName, Integer quantity,
      Double totalAmount, String poOrderNo, OrderStatus status, LocalDate orderDate,
      LocalDate deliveryDate, String orderNote) {
    this.id = id;
    this.customerName = customerName;
    this.productName = productName;
    this.quantity = quantity;
    this.totalAmount = totalAmount;
    this.poOrderNo = poOrderNo;
    this.status = status;
    this.orderDate = orderDate;
    this.deliveryDate = deliveryDate;
    this.orderNote = orderNote;
  }

  /** Sets the batched item summary rows belonging to this order. */
  public void setItems(List<DashboardOrderItemDTO> items) {
    this.items = items == null ? List.of() : items;
  }

  /** Returns the persisted order ID. */
  public Long getId() {
    return id;
  }

  /** Returns the joined client name displayed on the card. */
  public String getCustomerName() {
    return customerName;
  }

  /** Returns the legacy order-level product summary. */
  public String getProductName() {
    return productName;
  }

  /** Returns the legacy order-level quantity. */
  public Integer getQuantity() {
    return quantity;
  }

  /** Returns the total shown in the detail modal. */
  public Double getTotalAmount() {
    return totalAmount;
  }

  /** Returns the optional purchase order number. */
  public String getPoOrderNo() {
    return poOrderNo;
  }

  /** Returns the order status used for grouping and urgency rules. */
  public OrderStatus getStatus() {
    return status;
  }

  /** Returns the inclusive-range order date. */
  public LocalDate getOrderDate() {
    return orderDate;
  }

  /** Returns the delivery date used by cards and urgent notices. */
  public LocalDate getDeliveryDate() {
    return deliveryDate;
  }

  /** Returns the note displayed in the detail modal. */
  public String getOrderNote() {
    return orderNote;
  }

  /** Produces the dashboard's existing item-aware product summary and legacy fallback. */
  public String getDisplayProductSummary() {
    if (!items.isEmpty()) {
      String summary = items.stream().filter(item -> item.getProductName() != null).map(item -> {
        String name = item.getProductName().trim();
        return item.getQuantity() != null ? name + " [" + item.getQuantity() + "]" : name;
      }).filter(value -> !value.isBlank()).collect(Collectors.joining(", "));
      if (!summary.isBlank())
        return summary;
    }
    if (productName == null || productName.isBlank())
      return "-";
    return quantity == null ? productName : productName + " [" + quantity + "]";
  }

  /** Produces the dashboard's existing quantity summary used by client-side search. */
  public String getDisplayQuantitySummary() {
    if (!items.isEmpty()) {
      String summary = items.stream().map(item -> {
        String name = item.getProductName() != null ? item.getProductName().trim() : "Product";
        return item.getQuantity() != null ? name + " [" + item.getQuantity() + "]" : name;
      }).filter(value -> !value.isBlank()).collect(Collectors.joining(", "));
      if (!summary.isBlank())
        return summary;
    }
    return quantity == null ? "-" : quantity.toString();
  }
}
