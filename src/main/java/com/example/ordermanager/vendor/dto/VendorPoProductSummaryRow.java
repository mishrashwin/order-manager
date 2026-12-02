package com.example.ordermanager.vendor.dto;

import java.math.BigDecimal;

/** One product and quantity pair used to assemble a Vendor PO list summary. */
public class VendorPoProductSummaryRow {
  private final Long vendorPoId;
  private final String productName;
  private final BigDecimal quantity;

  /** Creates a scalar product summary row without loading the PO item entity. */
  public VendorPoProductSummaryRow(Long vendorPoId, String productName, BigDecimal quantity) {
    this.vendorPoId = vendorPoId;
    this.productName = productName;
    this.quantity = quantity;
  }

  public Long getVendorPoId() {
    return vendorPoId;
  }

  public String getProductName() {
    return productName;
  }

  public BigDecimal getQuantity() {
    return quantity;
  }
}
