package com.example.ordermanager.order.controller;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.ordermanager.order.entity.OrderItem;
import com.example.ordermanager.product.entity.Product;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class OrderFormTemplateTest {

  private static final Path TEMPLATE_PATH =
      Path.of("src", "main", "resources", "templates", "orders", "form.html");

  @Test
  void orderForm_postsToCreateForNewOrdersAndUpdateForExistingOrders() throws IOException {
    String template = Files.readString(TEMPLATE_PATH, StandardCharsets.UTF_8);

    assertThat(template).contains(
        "th:action=\"${order.id == null} ? @{/orders} : @{/orders/update/{id}(id=${order.id})}\"");
    assertThat(template).contains("id=\"addProductLink\"");
    assertThat(template).contains(
        "@{/products/new(returnTo=${order.id == null ? '/orders/new' : '/orders/edit/' + order.id})}");
    assertThat(template).contains("const orderDraftStorageKey");
    assertThat(template).contains("id=\"orderQuantitySummary\"");
    assertThat(template).contains("id=\"orderTotalAmountSummary\"");
    assertThat(template).contains("productRows: collectProductRows()");
    assertThat(template).contains("th:classappend=\"${dateError} ? ' is-invalid' : ''\"");
    assertThat(template).contains("th:if=\"${dateError}\"");
    assertThat(template).contains("id=\"dateClientError\"");
    assertThat(template).contains("function validateOrderDatesOnClient()");
    assertThat(template).contains("function areMandatoryOrderFieldsFilled()");
    assertThat(template).contains("function updateOrderSubmitState()");
    assertThat(template).contains("Delivery date must be on or after order date.");
    assertThat(template)
        .contains("th:field=\"*{poOrderNo}\" placeholder=\"e.g., PO-2026-001\" required");
    assertThat(template).contains("th:field=\"*{orderDate}\"");
    assertThat(template).contains("th:field=\"*{deliveryDate}\"");
    assertThat(template).contains("name=\"itemProductIds\" required");
    assertThat(template).contains("name=\"itemQuantities\" min=\"1\" placeholder=\"Qty\" required");
    assertThat(template).contains(
        "name=\"itemPreGstUnitPrices\" step=\"0.01\" min=\"0\" placeholder=\"Unit Price\" required");
    assertThat(template).contains("item.editablePreGstUnitPrice");
    assertThat(template).contains("item.gstInclusiveUnitPrice != null ? ");
    assertThat(template).contains("id=\"orderSubmitBtn\"");
    assertThat(template).contains(
        "submitButton.disabled = !(areMandatoryOrderFieldsFilled() && validateOrderDatesOnClient())");
    assertThat(template).doesNotContain("th:field=\"*{quantity}\" min=\"1\" required");
    assertThat(template)
        .doesNotContain("th:field=\"*{totalAmount}\" step=\"0.01\" min=\"0\" required");
  }

  /** Reconstructs a legacy line's base price from its stored inclusive unit price. */
  @Test
  void legacyOrderItem_withoutStoredPreGstPriceUsesCurrentProductGst() {
    Product product = productWithGst("5.00");
    OrderItem item = legacyItem(product, 105.0);

    assertThat(item.getEditablePreGstUnitPrice()).isEqualByComparingTo("100.00");
  }

  /** Shows that a catalog GST change alters reconstruction because historical GST is not stored. */
  @Test
  void legacyOrderItem_changedProductGstChangesReconstructedBasePrice() {
    Product product = productWithGst("10.00");
    OrderItem item = legacyItem(product, 105.0);

    assertThat(item.getEditablePreGstUnitPrice()).isEqualByComparingTo("95.45");
  }

  /** Uses the inclusive legacy price unchanged when Product GST is zero or missing. */
  @Test
  void legacyOrderItem_zeroOrMissingGstUsesInclusiveUnitPriceAsBase() {
    assertThat(legacyItem(productWithGst("0.00"), 80.0).getEditablePreGstUnitPrice())
        .isEqualByComparingTo("80.00");
    assertThat(legacyItem(productWithGst(null), 80.0).getEditablePreGstUnitPrice())
        .isEqualByComparingTo("80.00");
  }

  /** Creates a Product fixture with the given current GST rate. */
  private Product productWithGst(String gst) {
    Product product = new Product();
    product.setGstPercentage(gst == null ? null : new BigDecimal(gst));
    return product;
  }

  /** Creates a legacy item with no pre-GST snapshot and a stored inclusive unit price. */
  private OrderItem legacyItem(Product product, double inclusivePrice) {
    OrderItem item = new OrderItem();
    item.setProduct(product);
    item.setUnitPrice(inclusivePrice);
    item.setQuantity(1);
    return item;
  }
}

