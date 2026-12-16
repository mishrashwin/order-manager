package com.example.ordermanager.vendor.service;

import com.example.ordermanager.company.entity.Company;
import com.example.ordermanager.company.entity.CompanyAddress;
import com.example.ordermanager.company.repository.CompanyAddressRepository;
import com.example.ordermanager.company.repository.CompanyRepository;
import com.example.ordermanager.product.entity.Product;
import com.example.ordermanager.product.repository.ProductRepository;
import com.example.ordermanager.utils.SecurityContextHelper;
import com.example.ordermanager.vendor.entity.Vendor;
import com.example.ordermanager.vendor.entity.VendorPo;
import com.example.ordermanager.vendor.entity.VendorPoAddressSnapshot;
import com.example.ordermanager.vendor.entity.VendorPoCompanyAddressSnapshot;
import com.example.ordermanager.vendor.entity.VendorPoItem;
import com.example.ordermanager.vendor.entity.VendorPoStatus;
import com.example.ordermanager.vendor.dto.VendorPoListRow;
import com.example.ordermanager.vendor.dto.VendorPoProductSummaryRow;
import com.example.ordermanager.vendor.repository.VendorPoRepository;
import com.example.ordermanager.vendor.repository.VendorRepository;
import com.example.ordermanager.vendor.service.impl.VendorPoServiceImpl;
import com.example.ordermanager.vendor.service.impl.VendorPoNumberSequence;
import com.example.ordermanager.vendor.service.VendorPoCalculationService;
import com.example.ordermanager.vendor.repository.VendorPoTermsTemplateRepository;
import com.example.ordermanager.vendor.repository.VendorPoDeliveryTermRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VendorPoServiceTest {

  @Mock
  VendorPoRepository vendorPoRepository;
  @Mock
  VendorRepository vendorRepository;
  @Mock
  CompanyRepository companyRepository;
  @Mock
  CompanyAddressRepository companyAddressRepository;
  @Mock
  ProductRepository productRepository;
  @Mock
  com.example.ordermanager.user.repository.UserRepository userRepository;
  @Mock
  SecurityContextHelper securityContextHelper;
  @Mock
  com.example.ordermanager.vendor.service.VendorPdfService vendorPdfService;
  @Mock
  com.example.ordermanager.utils.Helper helper;
  @Mock
  VendorPoTermsTemplateRepository termsTemplateRepository;
  @Mock
  VendorPoDeliveryTermRepository deliveryTermRepository;
  @Mock
  VendorPoNumberSequence poNumberSequence;

  VendorPoServiceImpl service;
  private Company testCompany;
  private Vendor testVendor;
  private VendorPo testVendorPo;
  private CompanyAddress defaultAddress;

  @BeforeEach
  void setUp() {
    service = new VendorPoServiceImpl(vendorPoRepository, companyAddressRepository,
        vendorRepository, companyRepository, productRepository, userRepository,
        securityContextHelper, vendorPdfService, helper, new VendorPoCalculationService(),
        termsTemplateRepository, deliveryTermRepository, new ObjectMapper(), poNumberSequence);

    // Setup test data
    testCompany = new Company();
    testCompany.setId(1L);
    testCompany.setName("Test Company");
    testCompany.setGstn("COMPANY-GST");
    testCompany.setAddress("Company Header Road\nSuite HQ");
    lenient().when(helper.extractInitials("Test Company")).thenReturn("TC");
    lenient().when(poNumberSequence.nextNumber(1L, "TC")).thenReturn(1L);

    testVendor = new Vendor();
    testVendor.setId(1L);
    testVendor.setCompanyName("Test Vendor");
    testVendor.setEmail("vendor@test.com");
    testVendor.setDefaultPaymentTerms("Net 30 days");
    testVendor.setCompany(testCompany);
    defaultAddress = new CompanyAddress();
    defaultAddress.setId(9L);
    defaultAddress.setCompany(testCompany);
    defaultAddress.setNickname("Main");
    defaultAddress.setAddressLine1("Default Bill and Ship Road");
    defaultAddress.setGstin("ADDRESS-GST");
    defaultAddress.setDrugLicenseNumber("DL-1");
    defaultAddress.setActive(true);
    defaultAddress.setDefaultBillTo(true);
    defaultAddress.setDefaultShipTo(true);
    lenient().when(companyAddressRepository.findByCompany_IdAndActiveTrueAndDefaultBillToTrue(1L))
        .thenReturn(Optional.of(defaultAddress));
    lenient().when(companyAddressRepository.findByCompany_IdAndActiveTrueAndDefaultShipToTrue(1L))
        .thenReturn(Optional.of(defaultAddress));
    lenient().when(companyAddressRepository.findByIdAndCompany_Id(9L, 1L))
        .thenReturn(Optional.of(defaultAddress));

    testVendorPo = new VendorPo();
    testVendorPo.setId(1L);
    testVendorPo.setPoNumber("PO-001");
    testVendorPo.setVendor(testVendor);
    testVendorPo.setCompany(testCompany);
    testVendorPo.setDeliveryDate(LocalDate.now().plusWeeks(2));
    testVendorPo.setStatus(VendorPoStatus.DRAFT);
    testVendorPo.setTotalAmount(1000.00);
    testVendorPo.setFreightIncluded(true);
    testVendorPo.setFreightTaxable(false);
    testVendorPo.setPackingIncluded(true);
    testVendorPo.setPackingTaxable(false);
    testVendorPo.setBillToAddress(defaultAddress);
    testVendorPo.setShipToAddress(defaultAddress);
    VendorPoAddressSnapshot addressSnapshot = new VendorPoAddressSnapshot();
    addressSnapshot.setAddressLine1("Existing Bill/Ship Snapshot");
    addressSnapshot.setGstin("ADDRESS-GST");
    testVendorPo.setBillToSnapshot(addressSnapshot);
    VendorPoAddressSnapshot shipSnapshot = new VendorPoAddressSnapshot();
    shipSnapshot.setAddressLine1("Existing Ship Snapshot");
    testVendorPo.setShipToSnapshot(shipSnapshot);
    VendorPoCompanyAddressSnapshot headerSnapshot = new VendorPoCompanyAddressSnapshot();
    headerSnapshot.setAddress("Company Header Road\nSuite HQ");
    testVendorPo.setCompanyAddressSnapshot(headerSnapshot);
  }

  @Test
  void createVendorPo_callsSave() {
    testVendorPo.setId(null);
    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(1L);
    when(companyRepository.findById(1L)).thenReturn(Optional.of(testCompany));
    when(vendorRepository.findByIdAndCompany_Id(1L, 1L)).thenReturn(Optional.of(testVendor));
    when(helper.extractInitials("Test Company")).thenReturn("TC");
    when(vendorPoRepository.save(any(VendorPo.class))).thenAnswer(i -> i.getArgument(0));

    VendorPo result = service.createVendorPo(testVendorPo);

    verify(vendorPoRepository, times(2)).save(testVendorPo);
    assertEquals(testCompany, result.getCompany());
    assertEquals(VendorPoStatus.DRAFT, result.getStatus());
    assertEquals("TC001", result.getPoNumber());
    assertEquals("ADDRESS-GST", result.getBuyerGstin());
    assertEquals("DL-1", result.getBillToSnapshot().getDrugLicenseNumber());
    assertEquals("Company Header Road\nSuite HQ",
        result.getCompanyAddressSnapshot().getAddress());
    assertEquals("Default Bill and Ship Road", result.getBillToSnapshot().getAddressLine1());
    assertEquals("Default Bill and Ship Road", result.getShipToSnapshot().getAddressLine1());
    assertEquals("Net 30 days", result.getPaymentTerms());
  }

  /** Changing the Bill To selection refreshes only its snapshot, not the Company header. */
  @Test
  void updateVendorPo_changingBillToKeepsHeaderAndShipToIndependent() {
    CompanyAddress newBillTo = address(10L, "New Bill To Road");
    when(companyAddressRepository.findByIdAndCompany_Id(10L, 1L))
        .thenReturn(Optional.of(newBillTo));

    VendorPo result = updateDraftAddressSelection(newBillTo, null);

    assertEquals("Company Header Road\nSuite HQ",
        result.getCompanyAddressSnapshot().getAddress());
    assertEquals("New Bill To Road", result.getBillToSnapshot().getAddressLine1());
    assertEquals("Existing Ship Snapshot", result.getShipToSnapshot().getAddressLine1());
  }

  /** Changing the Ship To selection refreshes only its snapshot, not the Company header. */
  @Test
  void updateVendorPo_changingShipToKeepsHeaderAndBillToIndependent() {
    CompanyAddress newShipTo = address(11L, "New Ship To Road");
    when(companyAddressRepository.findByIdAndCompany_Id(11L, 1L))
        .thenReturn(Optional.of(newShipTo));

    VendorPo result = updateDraftAddressSelection(null, newShipTo);

    assertEquals("Company Header Road\nSuite HQ",
        result.getCompanyAddressSnapshot().getAddress());
    assertEquals("Existing Bill/Ship Snapshot", result.getBillToSnapshot().getAddressLine1());
    assertEquals("New Ship To Road", result.getShipToSnapshot().getAddressLine1());
  }

  /** Keeps Bill To and Ship To snapshots unchanged when Company.address is edited. */
  @Test
  void updateVendorPo_companyAddressChangeDoesNotReplaceLocationSnapshots() {
    testCompany.setAddress("Updated Company Header Address");

    VendorPo result = updateDraftAddressSelection(null, null);

    assertEquals("Company Header Road\nSuite HQ",
        result.getCompanyAddressSnapshot().getAddress());
    assertEquals("Existing Bill/Ship Snapshot", result.getBillToSnapshot().getAddressLine1());
    assertEquals("Existing Ship Snapshot", result.getShipToSnapshot().getAddressLine1());
  }

  /** Builds a same-Company address used to verify independent PO address snapshots. */
  private CompanyAddress address(Long id, String line1) {
    CompanyAddress address = new CompanyAddress();
    address.setId(id);
    address.setCompany(testCompany);
    address.setNickname("Alternate " + id);
    address.setAddressLine1(line1);
    address.setActive(true);
    return address;
  }

  /** Saves a draft with optional new Bill To or Ship To choices through the production service. */
  private VendorPo updateDraftAddressSelection(CompanyAddress billTo, CompanyAddress shipTo) {
    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(1L);
    when(vendorPoRepository.findByIdAndCompany_Id(1L, 1L)).thenReturn(Optional.of(testVendorPo));
    when(companyRepository.findById(1L)).thenReturn(Optional.of(testCompany));
    when(vendorPoRepository.save(any(VendorPo.class))).thenAnswer(invocation -> invocation.getArgument(0));
    VendorPo submitted = new VendorPo();
    submitted.setBillToAddress(billTo);
    submitted.setShipToAddress(shipTo);
    submitted.setFreightIncluded(true);
    submitted.setFreightTaxable(false);
    submitted.setFreightAmount(BigDecimal.ZERO);
    submitted.setPackingIncluded(true);
    submitted.setPackingTaxable(false);
    submitted.setPackingAmount(BigDecimal.ZERO);

    return service.updateVendorPo(1L, submitted);
  }

  /** Verifies new PO financial snapshots retain explicitly loaded Company assets. */
  @Test
  void createVendorPo_snapshotsExplicitlyLoadedCompanyAssets() {
    testVendorPo.setId(null);
    byte[] logo = new byte[] {1, 2};
    byte[] signature = new byte[] {3, 4};
    com.example.ordermanager.company.repository.CompanyRepository.CompanyAssetProjection assets =
        mock(
            com.example.ordermanager.company.repository.CompanyRepository.CompanyAssetProjection.class);
    when(assets.getLogoData()).thenReturn(logo);
    when(assets.getLogoContentType()).thenReturn("image/png");
    when(assets.getSignatureData()).thenReturn(signature);
    when(assets.getSignatureContentType()).thenReturn("image/jpeg");
    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(1L);
    when(companyRepository.findById(1L)).thenReturn(Optional.of(testCompany));
    when(companyRepository.findAssetsByCompanyId(1L)).thenReturn(Optional.of(assets));
    when(vendorRepository.findByIdAndCompany_Id(1L, 1L)).thenReturn(Optional.of(testVendor));
    when(vendorPoRepository.save(any(VendorPo.class))).thenAnswer(i -> i.getArgument(0));

    VendorPo result = service.createVendorPo(testVendorPo);

    assertArrayEquals(logo, result.getBuyerLogoData());
    assertEquals("image/png", result.getBuyerLogoContentType());
    assertArrayEquals(signature, result.getBuyerSignatureData());
    assertEquals("image/jpeg", result.getBuyerSignatureContentType());
  }

  @Test
  void createVendorPo_withItems_calculatesTotals() {
    testVendorPo.setId(null);
    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(1L);
    when(companyRepository.findById(1L)).thenReturn(Optional.of(testCompany));
    when(vendorRepository.findByIdAndCompany_Id(1L, 1L)).thenReturn(Optional.of(testVendor));
    when(helper.extractInitials("Test Company")).thenReturn("TC");
    when(vendorPoRepository.save(any(VendorPo.class))).thenAnswer(i -> i.getArgument(0));

    // Setup items
    VendorPoItem item1 = new VendorPoItem();
    item1.setQuantity(2.00);
    item1.setUnitPrice(100.00);

    VendorPoItem item2 = new VendorPoItem();
    item2.setQuantity(3.00);
    item2.setUnitPrice(200.00);

    testVendorPo.setItems(Arrays.asList(item1, item2));

    VendorPo result = service.createVendorPo(testVendorPo);

    assertEquals(0, new BigDecimal("800.00").compareTo(result.getTotalAmount()));
    verify(vendorPoRepository, times(2)).save(testVendorPo);
  }

  @Test
  void getVendorPoById_returnsPo() {
    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(1L);
    when(vendorPoRepository.findByIdAndCompany_Id(1L, 1L)).thenReturn(Optional.of(testVendorPo));

    VendorPo result = service.getVendorPoById(1L);

    assertEquals(testVendorPo, result);
    verify(vendorPoRepository).findByIdAndCompany_Id(1L, 1L);
  }

  @Test
  void getVendorPoById_throwsExceptionWhenNotFound() {
    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(1L);
    when(vendorPoRepository.findByIdAndCompany_Id(1L, 1L)).thenReturn(Optional.empty());

    assertThrows(RuntimeException.class, () -> service.getVendorPoById(1L));
  }

  @Test
  void listVendorPos_returnsPagedResults() {
    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(1L);
    Page<VendorPo> expectedPage = new PageImpl<>(Arrays.asList(testVendorPo));
    when(vendorPoRepository.findByCompany_IdAndCurrentRevisionTrue(eq(1L), any(PageRequest.class)))
        .thenReturn(expectedPage);

    Page<VendorPo> result = service.listVendorPos(null, null, PageRequest.of(0, 50));

    assertEquals(expectedPage, result);
    verify(vendorPoRepository).findByCompany_IdAndCurrentRevisionTrue(eq(1L), any(PageRequest.class));
  }

  /** Verifies nonblank search is normalized and delegated tenant-wide before paging. */
  @Test
  void searchVendorPos_searchesAllCurrentCompanyPosFieldsBeforePaging() {
    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(1L);
    Page<VendorPo> expectedPage = new PageImpl<>(Arrays.asList(testVendorPo));
    when(vendorPoRepository.searchCurrentRevisionsByCompanyAndText(1L, "table",
        PageRequest.of(1, 10))).thenReturn(expectedPage);

    Page<VendorPo> result = service.searchVendorPos(null, null, " Table ", PageRequest.of(1, 10));

    assertEquals(expectedPage, result);
    verify(vendorPoRepository).searchCurrentRevisionsByCompanyAndText(1L, "table",
        PageRequest.of(1, 10));
    verify(vendorPoRepository, never()).findByCompany_IdAndCurrentRevisionTrue(1L,
        PageRequest.of(1, 10));
  }

  /** Verifies blank search returns the complete current-revision page for the tenant. */
  @Test
  void searchVendorPos_withBlankTermReturnsAllCurrentCompanyPos() {
    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(1L);
    Page<VendorPo> expectedPage = new PageImpl<>(Arrays.asList(testVendorPo));
    when(vendorPoRepository.findByCompany_IdAndCurrentRevisionTrue(1L, PageRequest.of(0, 10)))
        .thenReturn(expectedPage);

    Page<VendorPo> result = service.searchVendorPos(null, null, "  ", PageRequest.of(0, 10));

    assertEquals(expectedPage, result);
    verify(vendorPoRepository).findByCompany_IdAndCurrentRevisionTrue(1L, PageRequest.of(0, 10));
    verify(vendorPoRepository, never()).searchCurrentRevisionsByCompanyAndText(anyLong(),
        anyString(), any());
  }

  /** Verifies the optimized list batches summaries for page IDs and preserves display formatting. */
  @Test
  void searchVendorPoListRows_batchesCurrentPageSummaries() {
    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(1L);
    VendorPoListRow row = new VendorPoListRow(41L, "PO-041", "Vendor", LocalDate.now(),
        BigDecimal.TEN, VendorPoStatus.DRAFT, "creator", null);
    Page<VendorPoListRow> expected = new PageImpl<>(java.util.List.of(row));
    PageRequest pageable = PageRequest.of(2, 10);
    when(vendorPoRepository.searchCurrentRevisionListRowsByCompanyAndText(1L, "widget", pageable))
        .thenReturn(expected);
    when(vendorPoRepository.findProductSummaryRowsByPoIds(java.util.List.of(41L)))
        .thenReturn(java.util.List.of(
            new VendorPoProductSummaryRow(41L, " Widget ", new BigDecimal("2.900")),
            new VendorPoProductSummaryRow(41L, null, BigDecimal.ONE),
            new VendorPoProductSummaryRow(41L, " ", BigDecimal.ONE)));

    Page<VendorPoListRow> result = service.searchVendorPoListRows(" Widget ", pageable);

    assertEquals("Widget [2]", result.getContent().get(0).getDisplayProductSummary());
    verify(vendorPoRepository).findProductSummaryRowsByPoIds(java.util.List.of(41L));
  }

  /** Verifies no item summary query runs when the requested tenant page is empty. */
  @Test
  void searchVendorPoListRows_emptyPageSkipsSummaryQuery() {
    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(1L);
    when(vendorPoRepository.findCurrentRevisionListRowsByCompany(eq(1L), any(PageRequest.class)))
        .thenReturn(Page.empty());

    assertTrue(service.searchVendorPoListRows(null, PageRequest.of(0, 10)).isEmpty());
    verify(vendorPoRepository, never()).findProductSummaryRowsByPoIds(any());
  }

  @Test
  void updateVendorPo_updatesExistingPo() {
    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(1L);
    when(vendorPoRepository.findByIdAndCompany_Id(1L, 1L)).thenReturn(Optional.of(testVendorPo));
    when(vendorRepository.findByIdAndCompany_Id(1L, 1L)).thenReturn(Optional.of(testVendor));
    when(companyRepository.findById(1L)).thenReturn(Optional.of(testCompany));
    when(vendorPoRepository.save(any(VendorPo.class))).thenAnswer(i -> i.getArgument(0));

    testVendorPo.getBillToSnapshot().setAddressLine1("Frozen address line");
    testVendorPo.setNote("Updated note");
    VendorPo result = service.updateVendorPo(1L, testVendorPo);

    assertEquals("Updated note", result.getNote());
    assertEquals("PO-001", result.getPoNumber()); // PO number should remain unchanged
    assertEquals("Frozen address line", result.getBillToSnapshot().getAddressLine1());
    verify(vendorPoRepository).save(testVendorPo);
  }

  // Verifies that issued or otherwise non-DRAFT POs cannot be mutated.
  @Test
  void updateVendorPo_rejectsEveryNonDraftStatusWithoutSaving() {
    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(1L);
    when(vendorPoRepository.findByIdAndCompany_Id(1L, 1L)).thenReturn(Optional.of(testVendorPo));

    for (VendorPoStatus status : VendorPoStatus.values()) {
      if (status == VendorPoStatus.DRAFT) {
        continue;
      }
      testVendorPo.setStatus(status);

      IllegalStateException exception = assertThrows(IllegalStateException.class,
          () -> service.updateVendorPo(1L, new VendorPo()));

      assertEquals("Only DRAFT Vendor POs can be updated", exception.getMessage());
      verify(vendorPoRepository, never()).save(any(VendorPo.class));
    }
  }

  // Verifies that a tenant cannot update a PO owned by another company.
  @Test
  void updateVendorPo_rejectsPoOutsideAuthenticatedCompany() {
    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(1L);
    when(vendorPoRepository.findByIdAndCompany_Id(1L, 1L)).thenReturn(Optional.empty());

    assertThrows(IllegalStateException.class,
        () -> service.updateVendorPo(1L, new VendorPo()));

    verify(vendorPoRepository, never()).save(any(VendorPo.class));
  }

  @Test
  void deleteVendorPo_deletesPo() {
    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(1L);
    when(vendorPoRepository.findByIdAndCompany_Id(1L, 1L)).thenReturn(Optional.of(testVendorPo));

    service.deleteVendorPo(1L);

    verify(vendorPoRepository).delete(testVendorPo);
  }

  @Test
  void changeStatus_updatesStatus() {
    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(1L);
    when(vendorPoRepository.findLockedByIdAndCompany_Id(1L, 1L)).thenReturn(Optional.of(testVendorPo));
    when(vendorPoRepository.save(any(VendorPo.class))).thenAnswer(i -> i.getArgument(0));

    VendorPo result = service.changeStatus(1L, VendorPoStatus.SENT);

    assertEquals(VendorPoStatus.SENT, result.getStatus());
    verify(vendorPoRepository).save(testVendorPo);
  }

  @Test
  void generatePdf_returnsPdfBytes() {
    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(1L);
    when(vendorPoRepository.findByIdAndCompany_Id(1L, 1L)).thenReturn(Optional.of(testVendorPo));
    when(vendorPdfService.generatePdf(testVendorPo)).thenReturn(new byte[0]);

    byte[] result = service.generatePdf(1L);

    assertNotNull(result);
    assertEquals(0, result.length);
    verify(vendorPoRepository).findByIdAndCompany_Id(1L, 1L);
    verify(vendorPdfService).generatePdf(testVendorPo);
  }

  @Test
  void createVendorPo_throwsExceptionForInvalidCompany() {
    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(1L);
    when(companyRepository.findById(1L)).thenReturn(Optional.empty());

    assertThrows(RuntimeException.class, () -> service.createVendorPo(testVendorPo));
  }

  @Test
  void createVendorPo_withVendor_setsVendorDetails() {
    testVendorPo.setId(null);
    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(1L);
    when(companyRepository.findById(1L)).thenReturn(Optional.of(testCompany));
    when(vendorRepository.findByIdAndCompany_Id(1L, 1L)).thenReturn(Optional.of(testVendor));
    when(helper.extractInitials("Test Company")).thenReturn("TC");
    when(vendorPoRepository.save(any(VendorPo.class))).thenAnswer(i -> i.getArgument(0));

    testVendorPo.setVendor(testVendor);
    VendorPo result = service.createVendorPo(testVendorPo);

    assertEquals("Test Vendor", result.getVendorName());
    assertEquals(testVendor.getGstn(), result.getVendorGstn());
  }

  @Test
  void createVendorPo_withItems_setsItemDetails() {
    testVendorPo.setId(null);
    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(1L);
    when(companyRepository.findById(1L)).thenReturn(Optional.of(testCompany));
    when(vendorRepository.findByIdAndCompany_Id(1L, 1L)).thenReturn(Optional.of(testVendor));
    when(helper.extractInitials("Test Company")).thenReturn("TC");
    when(vendorPoRepository.save(any(VendorPo.class))).thenAnswer(i -> i.getArgument(0));

    Product product = new Product();
    product.setId(1L);
    product.setName("Test Product");
    product.setHsnCode("HSN123");
    product.setUnit("PCS");
    product.setCompany(testCompany);
    when(productRepository.findByIdAndCompany_Id(1L, 1L)).thenReturn(Optional.of(product));

    VendorPoItem item = new VendorPoItem();
    item.setProductId(product.getId());
    item.setQuantity(5.00);
    item.setUnitPrice(100.00);
    item.setUnit("EA");

    testVendorPo.setItems(Arrays.asList(item));
    VendorPo result = service.createVendorPo(testVendorPo);

    assertEquals("Test Product", result.getItems().get(0).getProductName());
    assertEquals("HSN123", result.getItems().get(0).getHsnCode());
    assertEquals("EA", result.getItems().get(0).getUnit());
  }

  /** Preserves a unit selected during a draft edit instead of replacing it with Product metadata. */
  @Test
  void updateVendorPo_preservesSelectedItemUnit() {
    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(1L);
    when(vendorPoRepository.findByIdAndCompany_Id(1L, 1L)).thenReturn(Optional.of(testVendorPo));
    when(companyRepository.findById(1L)).thenReturn(Optional.of(testCompany));
    when(productRepository.findByIdAndCompany_Id(1L, 1L)).thenAnswer(invocation -> {
      Product product = new Product();
      product.setId(1L);
      product.setName("Test Product");
      product.setUnit("1");
      product.setCompany(testCompany);
      product.setGstPercentage(BigDecimal.ZERO);
      return Optional.of(product);
    });
    when(vendorPoRepository.save(any(VendorPo.class))).thenAnswer(i -> i.getArgument(0));

    VendorPo request = new VendorPo();
    VendorPoItem item = new VendorPoItem();
    item.setProductId(1L);
    item.setUnit("Box");
    item.setQuantity(BigDecimal.ONE);
    item.setPricingUnit(BigDecimal.ONE);
    item.setPreGstUnitPrice(new BigDecimal("100.00"));
    request.setItems(Arrays.asList(item));
    request.setFreightIncluded(true);
    request.setFreightTaxable(false);
    request.setPackingIncluded(true);
    request.setPackingTaxable(false);

    VendorPo result = service.updateVendorPo(1L, request);

    assertEquals("Box", result.getItems().get(0).getUnit());
  }

  /** Confirms an issued PO is retained while an independent editable revision is created. */
  @Test
  void createRevision_keepsPriorVersionAndCopiesDraft() {
    testVendorPo.setStatus(VendorPoStatus.SENT);
    testVendorPo.setCurrentRevision(true);
    testVendorPo.setRevisionNumber(0);
    testVendorPo.setBuyerLogoData(new byte[] {1, 2});
    testVendorPo.setBuyerLogoContentType("image/png");
    testVendorPo.setBuyerSignatureData(new byte[] {3, 4});
    testVendorPo.setBuyerSignatureContentType("image/jpeg");
    testVendorPo.setIssuedPdf(new byte[] {0x25, 0x50, 0x44, 0x46});
    VendorPoAddressSnapshot frozenAddress = new VendorPoAddressSnapshot();
    frozenAddress.setAddressLine1("Frozen Road");
    testVendorPo.setBillToSnapshot(frozenAddress);
    testVendorPo.setTotalAmount(new BigDecimal("123.45"));
    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(1L);
    when(securityContextHelper.getCurrentUsername()).thenReturn("admin");
    when(vendorPoRepository.findLockedByIdAndCompany_Id(1L, 1L))
        .thenReturn(Optional.of(testVendorPo));
    when(vendorPoRepository.save(any(VendorPo.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    VendorPo revision = service.createRevision(1L);

    assertFalse(testVendorPo.isCurrentRevision());
    assertEquals(VendorPoStatus.SENT, testVendorPo.getStatus());
    assertTrue(revision.isCurrentRevision());
    assertEquals(VendorPoStatus.DRAFT, revision.getStatus());
    assertEquals(1, revision.getRevisionNumber());
    assertEquals(testVendorPo.getPoNumber(), revision.getPoNumber());
    assertArrayEquals(testVendorPo.getBuyerLogoData(), revision.getBuyerLogoData());
    assertArrayEquals(testVendorPo.getBuyerSignatureData(), revision.getBuyerSignatureData());
    assertArrayEquals(new byte[] {0x25, 0x50, 0x44, 0x46}, testVendorPo.getIssuedPdf());
    assertNotSame(testVendorPo.getBuyerLogoData(), revision.getBuyerLogoData());
    assertNotSame(testVendorPo.getBuyerSignatureData(), revision.getBuyerSignatureData());
    assertNotSame(testVendorPo.getBillToSnapshot(), revision.getBillToSnapshot());
    assertNotSame(testVendorPo.getCompanyAddressSnapshot(), revision.getCompanyAddressSnapshot());
    assertEquals("Frozen Road", revision.getBillToSnapshot().getAddressLine1());
    assertEquals("Company Header Road\nSuite HQ",
        revision.getCompanyAddressSnapshot().getAddress());
    assertEquals(0, new BigDecimal("123.45").compareTo(revision.getTotalAmount()));
    revision.getBuyerLogoData()[0] = 9;
    revision.getBillToSnapshot().setAddressLine1("Changed Road");
    revision.getCompanyAddressSnapshot().setAddress("Changed Revision Header");
    assertEquals(1, testVendorPo.getBuyerLogoData()[0]);
    assertEquals("Frozen Road", testVendorPo.getBillToSnapshot().getAddressLine1());
    assertEquals("Company Header Road\nSuite HQ",
        testVendorPo.getCompanyAddressSnapshot().getAddress());
    verifyNoInteractions(poNumberSequence);
  }

  /** Rejects revision lookup when the requested PO is outside the authenticated tenant. */
  @Test
  void createRevision_rejectsOtherTenant() {
    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(1L);
    when(vendorPoRepository.findLockedByIdAndCompany_Id(99L, 1L)).thenReturn(Optional.empty());

    assertThrows(IllegalArgumentException.class, () -> service.createRevision(99L));
  }

  /** Rejects Bill To and Ship To address IDs not found within the authenticated Company. */
  @Test
  void createVendorPo_rejectsCrossCompanyAddress() {
    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(1L);
    when(companyRepository.findById(1L)).thenReturn(Optional.of(testCompany));
    when(vendorRepository.findByIdAndCompany_Id(1L, 1L)).thenReturn(Optional.of(testVendor));
    when(helper.extractInitials("Test Company")).thenReturn("TC");
    CompanyAddress foreignAddress = new CompanyAddress();
    foreignAddress.setId(99L);
    testVendorPo.setBillToAddress(foreignAddress);

    assertThrows(IllegalArgumentException.class, () -> service.createVendorPo(testVendorPo));
    verify(vendorPoRepository, never()).save(any(VendorPo.class));
  }

  /** Uses legacy Company GSTIN compatibility when the selected Bill To has no GSTIN. */
  @Test
  void createVendorPo_fallsBackToCompanyGstin() {
    testVendorPo.setId(null);
    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(1L);
    when(companyRepository.findById(1L)).thenReturn(Optional.of(testCompany));
    when(vendorRepository.findByIdAndCompany_Id(1L, 1L)).thenReturn(Optional.of(testVendor));
    when(helper.extractInitials("Test Company")).thenReturn("TC");
    when(vendorPoRepository.save(any(VendorPo.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));
    defaultAddress.setGstin(null);

    VendorPo result = service.createVendorPo(testVendorPo);

    assertEquals("COMPANY-GST", result.getBuyerGstin());
  }
}

