package com.example.ordermanager.vendor.service;

import com.example.ordermanager.vendor.entity.Vendor;
import com.example.ordermanager.company.entity.Company;
import com.example.ordermanager.company.service.CompanyService;
import com.example.ordermanager.vendor.repository.VendorRepository;
import com.example.ordermanager.utils.Helper;
import com.example.ordermanager.utils.PhoneNumberUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class VendorService {

  private final VendorRepository vendorRepository;
  private final CompanyService companyService;
  private final Helper helper;

  public VendorService(VendorRepository vendorRepository, CompanyService companyService,
      Helper helper) {
    this.vendorRepository = vendorRepository;
    this.companyService = companyService;
    this.helper = helper;
  }

  public List<Vendor> getVendorsByCompanyId(Long companyId) {
    return vendorRepository.findByCompanyId(companyId);
  }

  public Page<Vendor> getVendorsByCompanyId(Long companyId, Pageable pageable) {
    return vendorRepository.findByCompanyId(companyId, pageable);
  }

  public Page<Vendor> searchVendors(Long companyId, String search, Pageable pageable) {
    if (search == null || search.trim().isEmpty()) {
      return vendorRepository.findByCompanyId(companyId, pageable);
    }
    return vendorRepository.findByCompanyIdAndCompanyNameContainingIgnoreCase(companyId, search,
        pageable);
  }

  public Vendor getVendorById(Long id) {
    return vendorRepository.findById(id).orElse(null);
  }

  /** Finds a Vendor only when it belongs to the authenticated Company's records. */
  public Vendor getVendorByIdAndCompanyId(Long id, Long companyId) {
    return vendorRepository.findByIdAndCompany_Id(id, companyId).orElse(null);
  }

  public Vendor saveVendorWithCompany(Vendor vendor, Long companyId) {
    Company company =
        companyService.getCompanyById(companyId).orElseThrow(() -> new IllegalArgumentException(
            "Company not found. Cannot create vendor without a company."));

    // Updates apply form fields to a Vendor already scoped to this Company.
    Vendor target = vendor;
    if (vendor.getId() != null) {
      target = vendorRepository.findByIdAndCompany_Id(vendor.getId(), companyId).orElseThrow(
          () -> new IllegalArgumentException("Vendor is not available for this company."));
    }

    validateRequiredFields(vendor);
    String normalizedPhone =
        PhoneNumberUtils.normalizeOptionalInternational(vendor.getPhone(), "Vendor Phone No");

    if (vendor.getId() != null) {
      target.setCompanyName(vendor.getCompanyName());
      target.setContactPerson(vendor.getContactPerson());
      target.setEmail(vendor.getEmail());
      target.setPhone(vendor.getPhone());
      target.setAddress(vendor.getAddress());
      target.setGstn(vendor.getGstn());
      target.setState(vendor.getState());
      target.setDefaultPaymentTerms(vendor.getDefaultPaymentTerms());
    } else {
      target.setCompany(company);
    }

    if (target.getCompanyName() != null) {
      target.setCompanyName(target.getCompanyName().trim().toUpperCase());
    }
    if (target.getContactPerson() != null) {
      target.setContactPerson(helper.toTitleCase(target.getContactPerson().trim()));
    }
    if (target.getEmail() != null) {
      target.setEmail(target.getEmail().trim());
    }
    if (target.getGstn() != null) {
      target.setGstn(target.getGstn().trim());
    }
    if (target.getAddress() != null) {
      target.setAddress(target.getAddress().trim());
    }

    target.setPhone(normalizedPhone);

    return vendorRepository.save(target);
  }

  private void validateRequiredFields(Vendor vendor) {
    if (vendor.getCompanyName() == null || vendor.getCompanyName().trim().isEmpty()) {
      throw new IllegalArgumentException("Vendor Company Name is required.");
    }
    if (vendor.getContactPerson() == null || vendor.getContactPerson().trim().isEmpty()) {
      throw new IllegalArgumentException("Vendor Contact Person is required.");
    }
    if (vendor.getEmail() == null || vendor.getEmail().trim().isEmpty()) {
      throw new IllegalArgumentException("Vendor Email is required.");
    }
    if (vendor.getPhone() == null || vendor.getPhone().trim().isEmpty()) {
      throw new IllegalArgumentException("Vendor Phone No is required.");
    }
    if (vendor.getGstn() == null || vendor.getGstn().trim().isEmpty()) {
      throw new IllegalArgumentException("Vendor GSTN is required.");
    }
    if (vendor.getState() == null) {
      throw new IllegalArgumentException("Vendor State is required.");
    }
    if (vendor.getAddress() == null || vendor.getAddress().trim().isEmpty()) {
      throw new IllegalArgumentException("Vendor Address is required.");
    }
  }

  public void deleteVendor(Long id) {
    vendorRepository.deleteById(id);
  }
}
