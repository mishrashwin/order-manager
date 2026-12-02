package com.example.ordermanager.vendor.dto;

import com.example.ordermanager.vendor.entity.VendorPoStatus;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Lightweight view model for one paginated Vendor PO list row. */
public class VendorPoListRow {
  private final Long id;
  private final String poNumber;
  private final String vendorName;
  private final LocalDate deliveryDate;
  private final BigDecimal totalAmount;
  private final VendorPoStatus status;
  private final String createdBy;
  private final String orderOwnerUsername;
  private String displayProductSummary = "-";

  /** Creates a list row from scalar PO and owner fields without loading entity associations. */
  public VendorPoListRow(Long id, String poNumber, String vendorName, LocalDate deliveryDate,
      BigDecimal totalAmount, VendorPoStatus status, String createdBy, String orderOwnerUsername) {
    this.id = id;
    this.poNumber = poNumber;
    this.vendorName = vendorName;
    this.deliveryDate = deliveryDate;
    this.totalAmount = totalAmount;
    this.status = status;
    this.createdBy = createdBy;
    this.orderOwnerUsername = orderOwnerUsername;
  }

  public Long getId() {
    return id;
  }

  public String getPoNumber() {
    return poNumber;
  }

  public String getVendorName() {
    return vendorName;
  }

  public LocalDate getDeliveryDate() {
    return deliveryDate;
  }

  public BigDecimal getTotalAmount() {
    return totalAmount;
  }

  public VendorPoStatus getStatus() {
    return status;
  }

  public String getCreatedBy() {
    return createdBy;
  }

  public String getOrderOwnerUsername() {
    return orderOwnerUsername;
  }

  public String getDisplayProductSummary() {
    return displayProductSummary;
  }

  /** Sets the batched product summary assembled for the current page. */
  public void setDisplayProductSummary(String displayProductSummary) {
    this.displayProductSummary =
        displayProductSummary == null || displayProductSummary.isBlank() ? "-"
            : displayProductSummary;
  }
}
