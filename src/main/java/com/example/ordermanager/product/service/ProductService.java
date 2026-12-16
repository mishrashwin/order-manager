package com.example.ordermanager.product.service;

import com.example.ordermanager.company.entity.Company;
import com.example.ordermanager.company.service.CompanyService;
import com.example.ordermanager.product.entity.Product;
import com.example.ordermanager.product.repository.ProductRepository;
import com.example.ordermanager.utils.Helper;
import com.example.ordermanager.vendor.entity.Vendor;
import com.example.ordermanager.vendor.repository.VendorRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ProductService {

  private final ProductRepository productRepository;
  private final CompanyService companyService;
  private final VendorRepository vendorRepository;
  private final Helper helper;

  public ProductService(ProductRepository productRepository, CompanyService companyService,
      VendorRepository vendorRepository, Helper helper) {
    this.productRepository = productRepository;
    this.companyService = companyService;
    this.vendorRepository = vendorRepository;
    this.helper = helper;
  }

  public List<Product> getProductsByCompanyId(Long companyId) {
    return productRepository.findByCompanyId(companyId);
  }

  public Page<Product> getProductsByCompanyId(Long companyId, Pageable pageable) {
    return productRepository.findByCompanyId(companyId, pageable);
  }

  public Page<Product> searchProducts(Long companyId, String search, Pageable pageable) {
    if (search == null || search.trim().isEmpty()) {
      return productRepository.findByCompanyId(companyId, pageable);
    }
    return productRepository.findByCompanyIdAndNameContainingIgnoreCase(companyId, search,
        pageable);
  }

  public Product getProductById(Long id) {
    return productRepository.findById(id).orElse(null);
  }

  /** Finds a Product only when it belongs to the authenticated Company's catalog. */
  public Product getProductByIdAndCompanyId(Long id, Long companyId) {
    return productRepository.findByIdAndCompany_Id(id, companyId).orElse(null);
  }

  public Product saveProductWithCompany(Product product, Long companyId) {
    Company company =
        companyService.getCompanyById(companyId).orElseThrow(() -> new IllegalArgumentException(
            "Company not found. Cannot create product without a company."));

    // Locate an existing Product within this Company before applying any form fields.
    Product target = product;
    if (product.getId() != null) {
      target = productRepository.findByIdAndCompany_Id(product.getId(), companyId).orElseThrow(
          () -> new IllegalArgumentException("Product is not available for this company."));
    }

    // Resolve references before changing the submitted or persisted Product instance.
    Long vendorId = product.getVendor() == null ? null : product.getVendor().getId();
    Vendor selectedVendor = vendorId == null ? null
        : vendorRepository.findByIdAndCompany_Id(vendorId, companyId)
            .orElseThrow(() -> new IllegalArgumentException(
                "Selected vendor is not available for this company."));

    Product candidate = copyEditableFields(product, new Product());
    candidate.setVendor(selectedVendor);
    normalizeAndValidateProduct(candidate);

    // Calculate GST-inclusive price from pre-GST price if pre-GST price is set
    if (candidate.getPreGstPrice() != null) {
      candidate.calculateGstInclusivePrice();
    } else if (candidate.getPrice() != null && candidate.getGstPercentage() != null) {
      // For backward compatibility: if only legacy price is set, calculate pre-GST price
      java.math.BigDecimal gstMultiplier = candidate.getGstPercentage()
          .divide(java.math.BigDecimal.valueOf(100), 2, java.math.RoundingMode.HALF_UP);
      java.math.BigDecimal preGstPrice = java.math.BigDecimal.valueOf(candidate.getPrice())
          .divide(java.math.BigDecimal.ONE.add(gstMultiplier), 2, java.math.RoundingMode.HALF_UP);
      candidate.setPreGstPrice(preGstPrice);
    }

    // Apply the validated candidate only after all lookups, validation, and calculations succeed.
    copyEditableFields(candidate, target);
    if (product.getId() == null) {
      target.setCompany(company);
    }
    return productRepository.save(target);
  }

  /** Copies only fields accepted from the Product form, leaving identity and Company untouched. */
  private Product copyEditableFields(Product source, Product target) {
    target.setName(source.getName());
    target.setSimilarName(source.getSimilarName());
    target.setDescription(source.getDescription());
    target.setBrand(source.getBrand());
    target.setCategory(source.getCategory());
    target.setPrice(source.getPrice());
    target.setPreGstPrice(source.getPreGstPrice());
    target.setGstInclusivePrice(source.getGstInclusivePrice());
    target.setHsnCode(source.getHsnCode());
    target.setUnit(source.getUnit());
    target.setGstPercentage(source.getGstPercentage());
    target.setVendor(source.getVendor());
    return target;
  }

  /** Validates and normalizes editable Product text on a temporary candidate. */
  private void normalizeAndValidateProduct(Product product) {
    if (product.getName() != null) {
      validateNoXmlBreakingCharacters(product.getName(), "Product name");
      product.setName(helper.toTitleCase(product.getName()));
    }
    if (product.getBrand() != null) {
      validateNoXmlBreakingCharacters(product.getBrand(), "Brand");
      product.setBrand(helper.toTitleCase(product.getBrand()));
    }
    if (product.getCategory() != null) {
      validateNoXmlBreakingCharacters(product.getCategory(), "Category");
      product.setCategory(helper.toTitleCase(product.getCategory()));
    }
  }

  /** Validates that text does not contain XML-breaking characters. */
  private void validateNoXmlBreakingCharacters(String text, String fieldName) {
    if (text.contains("<") || text.contains(">") || text.contains("&")) {
      throw new IllegalArgumentException(fieldName
          + " cannot contain XML-breaking characters (<, >, &). Please use HTML entities instead (e.g., &amp; for &).");
    }
  }

  public void deleteProduct(Long id) {
    productRepository.deleteById(id);
  }
}
