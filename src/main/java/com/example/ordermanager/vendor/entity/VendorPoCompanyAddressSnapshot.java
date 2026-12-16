package com.example.ordermanager.vendor.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Stores the Company's complete free-text header address on an individual PO revision. */
@Embeddable
@Getter
@Setter
@NoArgsConstructor
public class VendorPoCompanyAddressSnapshot {

  @Column(name = "company_header_address", columnDefinition = "TEXT")
  private String address;
}
