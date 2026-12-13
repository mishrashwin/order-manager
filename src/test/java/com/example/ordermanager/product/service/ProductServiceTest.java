package com.example.ordermanager.product.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.ordermanager.company.entity.Company;
import com.example.ordermanager.company.service.CompanyService;
import com.example.ordermanager.product.entity.Product;
import com.example.ordermanager.product.repository.ProductRepository;
import com.example.ordermanager.utils.Helper;
import com.example.ordermanager.vendor.entity.Vendor;
import com.example.ordermanager.vendor.repository.VendorRepository;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

  @Mock
  private ProductRepository productRepository;
  @Mock
  private CompanyService companyService;
  @Mock
  private VendorRepository vendorRepository;

  private ProductService productService;

  /** Creates the service with isolated repository collaborators for each test. */
  @BeforeEach
  void setUp() {
    productService =
        new ProductService(productRepository, companyService, vendorRepository, new Helper());
  }

  /** Creates a Product form with valid prices and normalized text inputs. */
  @Test
  void saveProductWithCompany_createsWithOwnedVendor() {
    Company company = company(3L);
    Vendor vendor = vendor(8L, company);
    Product form = productForm();
    form.setVendor(vendorReference(8L));
    when(companyService.getCompanyById(3L)).thenReturn(Optional.of(company));
    when(vendorRepository.findByIdAndCompany_Id(8L, 3L)).thenReturn(Optional.of(vendor));
    when(productRepository.save(any(Product.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    Product saved = productService.saveProductWithCompany(form, 3L);

    assertThat(saved).isSameAs(form);
    assertThat(saved.getCompany()).isSameAs(company);
    assertThat(saved.getVendor()).isSameAs(vendor);
    assertThat(saved.getName()).isEqualTo("Steel Rod");
    assertThat(saved.getGstInclusivePrice()).isEqualByComparingTo("118.00");
  }

  /** Updates an owned Product and retains server-managed Company ownership. */
  @Test
  void saveProductWithCompany_updatesOwnedProduct() {
    Company company = company(3L);
    Vendor vendor = vendor(8L, company);
    Product owned = productForm();
    owned.setId(12L);
    owned.setCompany(company);
    Product form = productForm();
    form.setId(12L);
    form.setName("Updated rod");
    form.setVendor(vendorReference(8L));
    form.setCompany(company(99L));
    when(companyService.getCompanyById(3L)).thenReturn(Optional.of(company));
    when(productRepository.findByIdAndCompany_Id(12L, 3L)).thenReturn(Optional.of(owned));
    when(vendorRepository.findByIdAndCompany_Id(8L, 3L)).thenReturn(Optional.of(vendor));
    when(productRepository.save(any(Product.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    Product saved = productService.saveProductWithCompany(form, 3L);

    assertThat(saved).isSameAs(owned);
    verify(productRepository).save(owned);
    assertThat(owned.getName()).isEqualTo("Updated Rod");
    assertThat(owned.getCompany()).isSameAs(company);
    assertThat(owned.getVendor()).isSameAs(vendor);
  }

  /** Rejects foreign and missing Product identifiers without repository writes. */
  @Test
  void saveProductWithCompany_rejectsForeignAndMissingProductIds() {
    Company company = company(3L);
    Product foreign = productForm();
    foreign.setId(22L);
    when(companyService.getCompanyById(3L)).thenReturn(Optional.of(company));
    when(productRepository.findByIdAndCompany_Id(22L, 3L)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> productService.saveProductWithCompany(foreign, 3L))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("Product is not available for this company.");
    verify(productRepository, never()).save(any(Product.class));

    Product missing = productForm();
    missing.setId(23L);
    when(productRepository.findByIdAndCompany_Id(23L, 3L)).thenReturn(Optional.empty());
    assertThatThrownBy(() -> productService.saveProductWithCompany(missing, 3L))
        .isInstanceOf(IllegalArgumentException.class);
    verify(productRepository, never()).save(any(Product.class));
  }

  /** Rejects cross-company and nonexistent Vendor references for creates and updates. */
  @Test
  void saveProductWithCompany_rejectsForeignAndMissingVendorReferences() {
    Company company = company(3L);
    Company foreignCompany = company(99L);
    Vendor foreignVendor = vendor(88L, foreignCompany);
    foreignVendor.setCompanyName("Foreign Vendor");
    when(companyService.getCompanyById(3L)).thenReturn(Optional.of(company));
    when(vendorRepository.findByIdAndCompany_Id(88L, 3L)).thenReturn(Optional.empty());

    Product create = productForm();
    create.setVendor(vendorReference(88L));
    assertThatThrownBy(() -> productService.saveProductWithCompany(create, 3L))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("Selected vendor is not available for this company.");
    verify(productRepository, never()).save(any(Product.class));
    assertThat(foreignVendor.getCompanyName()).isEqualTo("Foreign Vendor");
    assertThat(foreignVendor.getCompany()).isSameAs(foreignCompany);

    Product update = productForm();
    update.setId(12L);
    update.setVendor(vendorReference(88L));
    Product owned = productForm();
    owned.setId(12L);
    owned.setCompany(company);
    when(productRepository.findByIdAndCompany_Id(12L, 3L)).thenReturn(Optional.of(owned));
    assertThatThrownBy(() -> productService.saveProductWithCompany(update, 3L))
        .isInstanceOf(IllegalArgumentException.class);
    verify(productRepository, never()).save(any(Product.class));
    assertThat(owned.getName()).isEqualTo("steel rod");
    assertThat(foreignVendor.getCompanyName()).isEqualTo("Foreign Vendor");

    Product missingVendor = productForm();
    missingVendor.setVendor(vendorReference(89L));
    when(vendorRepository.findByIdAndCompany_Id(89L, 3L)).thenReturn(Optional.empty());
    assertThatThrownBy(() -> productService.saveProductWithCompany(missingVendor, 3L))
        .isInstanceOf(IllegalArgumentException.class);
    verify(productRepository, never()).save(any(Product.class));
  }

  /** Leaves the loaded Product unchanged when text validation rejects an update. */
  @Test
  void saveProductWithCompany_invalidUpdateTextLeavesOwnedProductUnchanged() {
    Company company = company(3L);
    Vendor vendor = vendor(8L, company);
    Product owned = productForm();
    owned.setId(31L);
    owned.setCompany(company);
    owned.setVendor(vendor);
    owned.setDescription("Original description");
    owned.setHsnCode("1001");
    owned.setUnit("PCS");
    Product form = productForm();
    form.setId(31L);
    form.setName("Invalid <name>");
    form.setDescription("Changed description");
    form.setVendor(vendorReference(8L));
    form.setHsnCode("9999");
    form.setUnit("BOX");
    when(companyService.getCompanyById(3L)).thenReturn(Optional.of(company));
    when(productRepository.findByIdAndCompany_Id(31L, 3L)).thenReturn(Optional.of(owned));
    when(vendorRepository.findByIdAndCompany_Id(8L, 3L)).thenReturn(Optional.of(vendor));

    assertThatThrownBy(() -> productService.saveProductWithCompany(form, 3L))
        .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Product name");

    assertThat(owned.getName()).isEqualTo("steel rod");
    assertThat(owned.getBrand()).isEqualTo("steel co");
    assertThat(owned.getCategory()).isEqualTo("raw material");
    assertThat(owned.getDescription()).isEqualTo("Original description");
    assertThat(owned.getHsnCode()).isEqualTo("1001");
    assertThat(owned.getUnit()).isEqualTo("PCS");
    assertThat(owned.getVendor()).isSameAs(vendor);
    assertThat(owned.getCompany()).isSameAs(company);
    assertThat(owned.getPreGstPrice()).isEqualByComparingTo("100.00");
    assertThat(owned.getGstPercentage()).isEqualByComparingTo("18.00");
    verify(productRepository, never()).save(any(Product.class));
  }

  /** Leaves the optional Vendor association null when no Vendor ID is submitted. */
  @Test
  void saveProductWithCompany_preservesNullableVendorBehavior() {
    Company company = company(3L);
    Product form = productForm();
    form.setVendor(null);
    when(companyService.getCompanyById(3L)).thenReturn(Optional.of(company));
    when(productRepository.save(any(Product.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    Product saved = productService.saveProductWithCompany(form, 3L);

    assertThat(saved.getVendor()).isNull();
    verify(vendorRepository, never()).findByIdAndCompany_Id(any(), any());
  }

  /** Creates a company fixture with a stable tenant identifier. */
  private Company company(Long id) {
    Company company = new Company();
    company.setId(id);
    return company;
  }

  /** Creates a Vendor fixture owned by the supplied Company. */
  private Vendor vendor(Long id, Company company) {
    Vendor vendor = new Vendor();
    vendor.setId(id);
    vendor.setCompany(company);
    return vendor;
  }

  /** Creates an ID-only Vendor binding matching the catalog form submission. */
  private Vendor vendorReference(Long id) {
    Vendor vendor = new Vendor();
    vendor.setId(id);
    return vendor;
  }

  /** Creates valid form fields without a Vendor association. */
  private Product productForm() {
    Product product = new Product();
    product.setName("steel rod");
    product.setBrand("steel co");
    product.setCategory("raw material");
    product.setPreGstPrice(new BigDecimal("100.00"));
    product.setGstPercentage(new BigDecimal("18.00"));
    return product;
  }
}
