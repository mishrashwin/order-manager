package com.example.ordermanager.vendor.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.ordermanager.company.entity.Company;
import com.example.ordermanager.company.service.CompanyService;
import com.example.ordermanager.utils.Helper;
import com.example.ordermanager.vendor.entity.Vendor;
import com.example.ordermanager.vendor.repository.VendorRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class VendorServiceTest {

  @Mock
  private VendorRepository vendorRepository;
  @Mock
  private CompanyService companyService;

  private VendorService vendorService;

  @BeforeEach
  void setUp() {
    vendorService = new VendorService(vendorRepository, companyService, new Helper());
  }

  @Test
  void saveVendorWithCompany_normalizesPhoneAndFormatsNames() {
    Company company = new Company();
    company.setId(5L);

    Vendor vendor = new Vendor();
    vendor.setCompanyName("beta supply");
    vendor.setContactPerson("jane SMITH");
    vendor.setEmail("jane@example.com");
    vendor.setPhone("+1 (202) 555-0185");
    vendor.setGstn("27AAAPL1234C1ZV");
    vendor.setState(com.example.ordermanager.utils.IndianState.MAHARASHTRA);
    vendor.setAddress("123 Main Street");

    when(companyService.getCompanyById(5L)).thenReturn(Optional.of(company));
    when(vendorRepository.save(any(Vendor.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    Vendor saved = vendorService.saveVendorWithCompany(vendor, 5L);

    assertThat(saved.getCompanyName()).isEqualTo("BETA SUPPLY");
    assertThat(saved.getContactPerson()).isEqualTo("Jane Smith");
    assertThat(saved.getPhone()).isEqualTo("12025550185");
    assertThat(saved.getCompany().getId()).isEqualTo(5L);
  }

  @Test
  void saveVendorWithCompany_rejectsInvalidInternationalPhone() {
    Company company = new Company();
    company.setId(5L);

    Vendor vendor = new Vendor();
    vendor.setCompanyName("beta supply");
    vendor.setContactPerson("Jane Smith");
    vendor.setEmail("jane@example.com");
    vendor.setPhone("abc");
    vendor.setGstn("27AAAPL1234C1ZV");
    vendor.setState(com.example.ordermanager.utils.IndianState.MAHARASHTRA);
    vendor.setAddress("123 Main Street");

    when(companyService.getCompanyById(5L)).thenReturn(Optional.of(company));

    assertThatThrownBy(() -> vendorService.saveVendorWithCompany(vendor, 5L))
        .isInstanceOf(IllegalArgumentException.class).hasMessageContaining(
            "Vendor Phone No is invalid. Use country code + mobile number (for example +919876543210)");

    verify(vendorRepository, never()).save(any(Vendor.class));
  }

  @Test
  void saveVendorWithCompany_requiresGstnStateAndAddress() {
    Company company = new Company();
    company.setId(5L);

    Vendor vendor = new Vendor();
    vendor.setCompanyName("Beta Supply");
    vendor.setContactPerson("Jane Smith");
    vendor.setEmail("jane@example.com");
    vendor.setPhone("+919876543210");
    vendor.setGstn(" ");
    vendor.setState(null);
    vendor.setAddress(" ");

    when(companyService.getCompanyById(5L)).thenReturn(Optional.of(company));

    assertThatThrownBy(() -> vendorService.saveVendorWithCompany(vendor, 5L))
        .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("GSTN");

    verify(vendorRepository, never()).save(any(Vendor.class));
  }

  /** Updates an owned Vendor while preserving its Company and upload bookkeeping fields. */
  @Test
  void saveVendorWithCompany_updatesOwnedVendor() {
    Company company = new Company();
    company.setId(5L);
    Vendor owned = validVendor("Old Supply");
    owned.setId(12L);
    owned.setCompany(company);
    owned.setBulkUploadRequestId(77L);
    Vendor form = validVendor("new supply");
    form.setId(12L);
    form.setDefaultPaymentTerms("Net 30");
    form.setCompany(new Company());
    when(companyService.getCompanyById(5L)).thenReturn(Optional.of(company));
    when(vendorRepository.findByIdAndCompany_Id(12L, 5L)).thenReturn(Optional.of(owned));
    when(vendorRepository.save(any(Vendor.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    Vendor saved = vendorService.saveVendorWithCompany(form, 5L);

    assertThat(saved).isSameAs(owned);
    verify(vendorRepository).save(owned);
    assertThat(owned.getCompanyName()).isEqualTo("NEW SUPPLY");
    assertThat(owned.getCompany()).isSameAs(company);
    assertThat(owned.getBulkUploadRequestId()).isEqualTo(77L);
    assertThat(owned.getDefaultPaymentTerms()).isEqualTo("Net 30");
  }

  /** Rejects foreign or missing Vendor IDs without saving the submitted entity. */
  @Test
  void saveVendorWithCompany_rejectsForeignAndMissingVendorIds() {
    Company company = new Company();
    Vendor foreignForm = validVendor("Attacker Supply");
    foreignForm.setId(22L);
    when(companyService.getCompanyById(5L)).thenReturn(Optional.of(company));
    when(vendorRepository.findByIdAndCompany_Id(22L, 5L)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> vendorService.saveVendorWithCompany(foreignForm, 5L))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("Vendor is not available for this company.");
    verify(vendorRepository, never()).save(any(Vendor.class));
    assertThat(foreignForm.getCompanyName()).isEqualTo("Attacker Supply");
    assertThat(foreignForm.getCompany()).isNull();

    Vendor missingForm = validVendor("Missing Supply");
    missingForm.setId(23L);
    when(vendorRepository.findByIdAndCompany_Id(23L, 5L)).thenReturn(Optional.empty());
    assertThatThrownBy(() -> vendorService.saveVendorWithCompany(missingForm, 5L))
        .isInstanceOf(IllegalArgumentException.class);
    verify(vendorRepository, never()).save(any(Vendor.class));
  }

  /** Leaves all owned Vendor fields unchanged when submitted phone validation rejects an update. */
  @Test
  void saveVendorWithCompany_invalidUpdatePhoneLeavesOwnedVendorUnchanged() {
    Company company = new Company();
    company.setId(5L);
    Vendor owned = validVendor("Owned Supply");
    owned.setId(31L);
    owned.setCompany(company);
    owned.setDefaultPaymentTerms("Original terms");
    owned.setBulkUploadRequestId(77L);
    Vendor form = validVendor("Changed Supply");
    form.setId(31L);
    form.setPhone("bad");
    form.setDefaultPaymentTerms("Changed terms");
    when(companyService.getCompanyById(5L)).thenReturn(Optional.of(company));
    when(vendorRepository.findByIdAndCompany_Id(31L, 5L)).thenReturn(Optional.of(owned));

    assertThatThrownBy(() -> vendorService.saveVendorWithCompany(form, 5L))
        .isInstanceOf(IllegalArgumentException.class);

    assertThat(owned.getCompanyName()).isEqualTo("Owned Supply");
    assertThat(owned.getContactPerson()).isEqualTo("Jane Smith");
    assertThat(owned.getEmail()).isEqualTo("jane@example.com");
    assertThat(owned.getPhone()).isEqualTo("+919876543210");
    assertThat(owned.getAddress()).isEqualTo("123 Main Street");
    assertThat(owned.getGstn()).isEqualTo("27AAAPL1234C1ZV");
    assertThat(owned.getDefaultPaymentTerms()).isEqualTo("Original terms");
    assertThat(owned.getBulkUploadRequestId()).isEqualTo(77L);
    assertThat(owned.getCompany()).isSameAs(company);
    verify(vendorRepository, never()).save(any(Vendor.class));
  }

  /** Builds a valid form Vendor for service create and update tests. */
  private Vendor validVendor(String name) {
    Vendor vendor = new Vendor();
    vendor.setCompanyName(name);
    vendor.setContactPerson("Jane Smith");
    vendor.setEmail("jane@example.com");
    vendor.setPhone("+919876543210");
    vendor.setGstn("27AAAPL1234C1ZV");
    vendor.setState(com.example.ordermanager.utils.IndianState.MAHARASHTRA);
    vendor.setAddress("123 Main Street");
    return vendor;
  }

  /** Returns an owned Vendor through the company-scoped repository method. */
  @Test
  void getVendorByIdAndCompanyId_returnsOwnedVendor() {
    Vendor vendor = new Vendor();
    when(vendorRepository.findByIdAndCompany_Id(12L, 5L)).thenReturn(Optional.of(vendor));

    assertThat(vendorService.getVendorByIdAndCompanyId(12L, 5L)).isSameAs(vendor);
  }

  /** Returns no Vendor when the scoped lookup does not match the current Company. */
  @Test
  void getVendorByIdAndCompanyId_returnsNullForForeignVendor() {
    when(vendorRepository.findByIdAndCompany_Id(12L, 5L)).thenReturn(Optional.empty());

    assertThat(vendorService.getVendorByIdAndCompanyId(12L, 5L)).isNull();
  }
}

