package com.example.ordermanager.product.controller;

import com.example.ordermanager.order.repository.OrderItemRepository;
import com.example.ordermanager.product.dto.ProductOrderRef;
import com.example.ordermanager.product.entity.Product;
import com.example.ordermanager.product.service.ProductService;
import com.example.ordermanager.utils.PasswordVerificationService;
import com.example.ordermanager.utils.SecurityContextHelper;
import com.example.ordermanager.vendor.service.VendorService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/products")
public class ProductController {

  private static final String PRODUCT_FALLBACK_PATH = "/products";

  private final ProductService productService;
  private final VendorService vendorService;
  private final OrderItemRepository orderItemRepository;
  private final SecurityContextHelper securityContextHelper;
  private final PasswordVerificationService passwordVerificationService;

  public ProductController(ProductService productService, VendorService vendorService,
      OrderItemRepository orderItemRepository, SecurityContextHelper securityContextHelper,
      PasswordVerificationService passwordVerificationService) {
    this.productService = productService;
    this.vendorService = vendorService;
    this.orderItemRepository = orderItemRepository;
    this.securityContextHelper = securityContextHelper;
    this.passwordVerificationService = passwordVerificationService;
  }

  @GetMapping
  public String listProducts(@RequestParam(required = false) String search,
      @RequestParam(required = false, defaultValue = "0") int page,
      @RequestParam(required = false, defaultValue = "10") int size, Model model) {
    Long companyId = securityContextHelper.getCompanyIdFromContext();
    Pageable pageable = PageRequest.of(page, size);
    Page<Product> productsPage = productService.searchProducts(companyId, search, pageable);
    List<Product> products = productsPage.getContent();

    // Build order usage map in a single query (avoids N+1): productId -> list of order refs
    Map<Long, List<ProductOrderRef>> orderUsageMap = new HashMap<>();
    for (Product p : products) {
      orderUsageMap.put(p.getId(), new java.util.ArrayList<>());
    }
    orderItemRepository.findByProductCompanyId(companyId).forEach(item -> {
      Long productId = item.getProduct().getId();
      if (orderUsageMap.containsKey(productId)) {
        ProductOrderRef ref =
            new ProductOrderRef(item.getOrder().getId(), item.getOrder().getPoOrderNo());
        List<ProductOrderRef> refs = orderUsageMap.get(productId);
        boolean duplicate = refs.stream().anyMatch(r -> r.getOrderId().equals(ref.getOrderId()));
        if (!duplicate) {
          refs.add(ref);
        }
      }
    });

    // Keep only the latest 3 created orders per product to avoid unbounded growth in the list.
    orderUsageMap.replaceAll((productId, refs) -> refs.stream()
        .sorted(Comparator.comparing(ProductOrderRef::getOrderId).reversed()).limit(3).toList());

    model.addAttribute("products", products);
    model.addAttribute("currentPage", page + 1);
    model.addAttribute("totalPages", productsPage.getTotalPages());
    model.addAttribute("totalElements", productsPage.getTotalElements());
    model.addAttribute("orderUsageMap", orderUsageMap);
    model.addAttribute("search", search);
    return "products/list";
  }

  @GetMapping("/new")
  public String newProductForm(@RequestParam(required = false) String returnTo, Model model) {
    Long companyId = securityContextHelper.getCompanyIdFromContext();
    model.addAttribute("product", new Product());
    model.addAttribute("vendors", vendorService.getVendorsByCompanyId(companyId));
    model.addAttribute("returnTo", sanitizeReturnTo(returnTo));
    return "products/form";
  }

  @PostMapping
  public String saveProduct(@ModelAttribute Product product,
      @RequestParam(required = false) String returnTo, Model model,
      RedirectAttributes redirectAttributes) {
    try {
      boolean isUpdate = product.getId() != null;
      Long companyId = securityContextHelper.getCompanyIdFromContext();
      productService.saveProductWithCompany(product, companyId);
      redirectAttributes.addFlashAttribute("message",
          isUpdate ? "Product updated successfully." : "Product added successfully.");
      String redirectPath = sanitizeReturnTo(returnTo);
      return "redirect:" + redirectPath;
    } catch (IllegalArgumentException e) {
      model.addAttribute("error", e.getMessage());
      Long companyId = securityContextHelper.getCompanyIdFromContext();
      model.addAttribute("vendors", vendorService.getVendorsByCompanyId(companyId));
      model.addAttribute("product", product);
      model.addAttribute("returnTo", sanitizeReturnTo(returnTo));
      return "products/form";
    } catch (Exception e) {
      model.addAttribute("error", "Error saving product: " + e.getMessage());
      Long companyId = securityContextHelper.getCompanyIdFromContext();
      model.addAttribute("vendors", vendorService.getVendorsByCompanyId(companyId));
      model.addAttribute("product", product);
      model.addAttribute("returnTo", sanitizeReturnTo(returnTo));
      return "products/form";
    }
  }

  /** Loads an edit form only for a Product owned by the authenticated Company. */
  @GetMapping("/edit/{id}")
  public String editProduct(@PathVariable Long id, @RequestParam(required = false) String returnTo,
      Model model) {
    Long companyId = securityContextHelper.getCompanyIdFromContext();
    Product product = productService.getProductByIdAndCompanyId(id, companyId);
    if (product == null) {
      return "redirect:/products";
    }
    model.addAttribute("product", product);
    model.addAttribute("vendors", vendorService.getVendorsByCompanyId(companyId));
    model.addAttribute("returnTo", sanitizeReturnTo(returnTo));
    return "products/form";
  }

  private String sanitizeReturnTo(String returnTo) {
    if (returnTo == null || returnTo.isBlank()) {
      return PRODUCT_FALLBACK_PATH;
    }

    String normalized = normalizeReturnToCandidate(returnTo.trim());

    if (!normalized.startsWith("/") || normalized.startsWith("//") || normalized.contains("\r")
        || normalized.contains("\n")) {
      return PRODUCT_FALLBACK_PATH;
    }

    boolean allowed = normalized.startsWith("/orders") || normalized.startsWith("/products")
        || normalized.startsWith("/vendor/pos");
    return allowed ? normalized : PRODUCT_FALLBACK_PATH;
  }

  private String normalizeReturnToCandidate(String value) {
    String normalized = value;
    try {
      normalized = URLDecoder.decode(value, StandardCharsets.UTF_8);
    } catch (IllegalArgumentException ignored) {
      // Keep original value when URL decoding fails.
    }

    // Some browsers/framework paths can submit duplicate params as comma-joined values.
    int delimiter = normalized.indexOf(',');
    if (delimiter >= 0) {
      normalized = normalized.substring(0, delimiter).trim();
    }
    return normalized;
  }

  @PostMapping("/delete/{id}")
  @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
  public String deleteProduct(@PathVariable Long id, @RequestParam String password,
      RedirectAttributes redirectAttributes) {
    if (!passwordVerificationService.verifyCurrentUserPassword(password)) {
      redirectAttributes.addFlashAttribute("error", "Incorrect password. Product was not deleted.");
      return "redirect:/products";
    }
    try {
      productService.deleteProduct(id);
      redirectAttributes.addFlashAttribute("message", "Product deleted successfully.");
    } catch (Exception e) {
      redirectAttributes.addFlashAttribute("error", "Error deleting product: " + e.getMessage());
    }
    return "redirect:/products";
  }
}
