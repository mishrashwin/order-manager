package com.example.ordermanager.order.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.ordermanager.client.entity.Client;
import com.example.ordermanager.client.service.ClientService;
import com.example.ordermanager.order.entity.Order;
import com.example.ordermanager.order.dto.OrderListRow;
import com.example.ordermanager.order.entity.OrderItem;
import com.example.ordermanager.order.entity.OrderStatus;
import com.example.ordermanager.order.service.OrderActivityService;
import com.example.ordermanager.order.service.OrderService;
import com.example.ordermanager.product.entity.Product;
import com.example.ordermanager.product.service.ProductService;
import com.example.ordermanager.user.entity.User;
import com.example.ordermanager.utils.PasswordVerificationService;
import com.example.ordermanager.utils.SecurityContextHelper;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.ui.ConcurrentModel;
import org.springframework.ui.Model;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import static org.mockito.ArgumentMatchers.isNull;

@ExtendWith(MockitoExtension.class)
class OrderControllerTest {

  @Mock
  private OrderService orderService;
  @Mock
  private OrderActivityService orderActivityService;
  @Mock
  private ClientService clientService;
  @Mock
  private ProductService productService;
  @Mock
  private SecurityContextHelper securityContextHelper;
  @Mock
  private PasswordVerificationService passwordVerificationService;

  private OrderController orderController;

  /** Confirms date reset retains search while Clear Search remains a separate action. */
  @Test
  void ordersTemplate_resetDatesPreservesSearchAndClearSearchIsSeparate() throws IOException {
    String template =
        Files.readString(Path.of("src", "main", "resources", "templates", "orders", "list.html"),
            StandardCharsets.UTF_8);
    int resetStart = template.indexOf("function resetDateRange()");
    String resetFunction =
        template.substring(resetStart, template.indexOf("</script>", resetStart));

    assertThat(resetFunction).contains("input[name=\"search\"]");
    assertThat(resetFunction).contains("params.set('search'");
    assertThat(resetFunction).contains("sessionStorage.setItem('orders-list-filters', query)");
    assertThat(resetFunction).contains("window.location.href = '/orders?' + query");
    assertThat(resetFunction).contains("window.location.href = '/orders'");
    assertThat(template).contains("title=\"Clear Search\"");
    assertThat(template).contains("sessionStorage.removeItem('orders-list-filters')");
    assertThat(resetFunction).doesNotContain("startDate", "endDate");
  }

  /** Confirms the Orders table renders UTC creation date/time and a fallback for legacy NULLs. */
  @Test
  void ordersTemplate_displaysCreatedOnAndNullFallback() throws IOException {
    String template =
        Files.readString(Path.of("src", "main", "resources", "templates", "orders", "list.html"),
            StandardCharsets.UTF_8);

    assertThat(template).contains("<th class=\"om-sortable\">Created On</th>");
    assertThat(template).contains("@orderCreatedAtDisplayFormatter.format(order.createdAt)");
    assertThat(template).contains("order.createdAt.toInstant().toEpochMilli() : ''");
    assertThat(template).contains("#temporals.format(order.orderDate, 'dd MMM yyyy')");
  }

  @BeforeEach
  void setUp() {
    orderController = new OrderController(orderService, orderActivityService, clientService,
        productService, securityContextHelper, passwordVerificationService);
  }

@Test
void listOrders_success_defaultsToAllOrderHistory() {
    List<Order> orders = Arrays.asList(new Order(), new Order());

    List<OrderListRow> rows = orders.stream()
        .map(order -> new OrderListRow(order, "-"))
        .toList();

    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(5L);

    when(orderService.searchOrderList(
            eq(5L),
            isNull(),
            isNull(),
            isNull(),
            any(Pageable.class)))
        .thenReturn(new PageImpl<>(rows));

    Model model = new ConcurrentModel();
    String view = orderController.listOrders(null, null, null, 0, 10, model);

    assertThat(view).isEqualTo("orders/list");
    assertThat(model.getAttribute("orders")).isEqualTo(rows);

    verify(orderService).searchOrderList(
        5L, null, null, null, PageRequest.of(0, 10));
}

  @Test
  void listOrders_withDateRange_passesRangeToSearchService() {
    List<Order> orders = List.of(new Order());
    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(5L);
    when(orderService.searchOrderList(eq(5L), eq("widget"), eq(LocalDate.of(2025, 1, 10)),
        eq(LocalDate.of(2025, 1, 20)), any(Pageable.class))).thenReturn(new PageImpl<>(orders.stream()
            .map(order -> new OrderListRow(order, "-")).toList()));

    Model model = new ConcurrentModel();
    String view = orderController.listOrders("2025-01-10", "2025-01-20", "widget", 0, 10, model);

    assertThat(view).isEqualTo("orders/list");
    assertThat(((List<?>) model.getAttribute("orders"))).hasSize(1);
    verify(orderService).searchOrderList(5L, "widget", LocalDate.of(2025, 1, 10),
        LocalDate.of(2025, 1, 20), PageRequest.of(0, 10));
  }

  /** Clears invalid date and search values when the controller falls back to unfiltered history. */
  @Test
  void listOrders_invalidPartialDates_clearsControlsAndResetsPage() {
    List<OrderListRow> allHistory = List.of(new OrderListRow(new Order(), "-"));
    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(5L);
    when(orderService.searchOrderList(5L, "stale term", LocalDate.of(2025, 1, 10), null,
        PageRequest.of(4, 10))).thenThrow(
            new IllegalArgumentException("Enter both start and end dates, or clear both dates."));
    when(orderService.searchOrderList(5L, null, null, null, PageRequest.of(0, 10)))
        .thenReturn(new PageImpl<>(allHistory));

    Model model = new ConcurrentModel();
    orderController.listOrders("2025-01-10", null, "stale term", 4, 10, model);

    assertThat(model.getAttribute("orders")).isEqualTo(allHistory);
    assertThat(model.getAttribute("startDate")).isNull();
    assertThat(model.getAttribute("endDate")).isNull();
    assertThat(model.getAttribute("search")).isNull();
    assertThat(model.getAttribute("currentPage")).isEqualTo(1);
    assertThat(model.getAttribute("filterError"))
        .isEqualTo("Enter both start and end dates, or clear both dates.");
    verify(orderService).searchOrderList(5L, null, null, null, PageRequest.of(0, 10));
  }

  /** Clears malformed dates and search before rendering the all-history fallback. */
  @Test
  void listOrders_malformedDate_clearsControlsAndReturnsAllHistory() {
    List<OrderListRow> allHistory = List.of(new OrderListRow(new Order(), "-"));
    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(5L);
    when(orderService.searchOrderList(5L, null, null, null, PageRequest.of(0, 10)))
        .thenReturn(new PageImpl<>(allHistory));

    Model model = new ConcurrentModel();
    orderController.listOrders("not-a-date", "2025-01-20", "stale term", 0, 10, model);

    assertThat(model.getAttribute("orders")).isEqualTo(allHistory);
    assertThat(model.getAttribute("startDate")).isNull();
    assertThat(model.getAttribute("endDate")).isNull();
    assertThat(model.getAttribute("search")).isNull();
    assertThat(model.getAttribute("filterError")).isEqualTo("Enter dates using yyyy-MM-dd format.");
    verify(orderService).searchOrderList(5L, null, null, null, PageRequest.of(0, 10));
  }

  @Test
  void showCreateForm_success_returnsFormWithClientsAndStatuses() {
    List<Client> clients = List.of(new Client());
    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(5L);
    when(clientService.getClientsByCompanyId(5L)).thenReturn(clients);

    Model model = new ConcurrentModel();
    String view = orderController.showCreateForm(model);

    assertThat(view).isEqualTo("orders/form");
    assertThat(model.getAttribute("order")).isNotNull();
    assertThat(model.getAttribute("clients")).isEqualTo(clients);
    assertThat(model.getAttribute("statuses")).isEqualTo(Arrays.asList(OrderStatus.values()));
  }

  @Test
  void saveOrder_createSuccess_redirectsToOrdersWithFlashMessage() {
    Order order = new Order();
    order.setProductName("Widget");
    order.setQuantity(10);
    order.setTotalAmount(100.0);
    Model model = new ConcurrentModel();
    RedirectAttributes redirectAttributes = new RedirectAttributesModelMap();

    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(5L);
    when(orderService.createOrderWithCompany(order, 5L)).thenReturn(order);

    String view = orderController.saveOrder(order, null, null, null, model, redirectAttributes);

    assertThat(view).isEqualTo("redirect:/orders");
    assertThat(redirectAttributes.getFlashAttributes().get("message"))
        .isEqualTo("Order created successfully");
    verify(orderService).createOrderWithCompany(order, 5L);
  }

  /** Binds a submitted pre-GST price and resolves its Product inside the authenticated tenant. */
  @Test
  void saveOrder_withFivePercentProduct_preservesSubmittedPreGstPrice() {
    Order order = new Order();
    Product product = product(8L, "5.00", "120.00");
    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(5L);
    when(productService.getProductByIdAndCompanyId(8L, 5L)).thenReturn(product);
    when(orderService.createOrderWithCompany(order, 5L)).thenReturn(order);

    orderController.saveOrder(order, List.of(8L), List.of(2), List.of(100.0), new ConcurrentModel(),
        new RedirectAttributesModelMap());

    OrderItem item = order.getOrderItems().get(0);
    assertThat(item.getPreGstUnitPrice()).isEqualByComparingTo("100.00");
    assertThat(item.getUnitPrice()).isEqualTo(100.0);
    assertThat(item.getProduct()).isSameAs(product);
    verify(productService).getProductByIdAndCompanyId(8L, 5L);
  }

  /** Uses submitted edit price instead of the Product's current catalog price. */
  @Test
  void updateOrder_preservesSubmittedPreGstPrice() {
    Order existing = new Order();
    Order update = new Order();
    Product product = product(8L, "5.00", "120.00");
    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(5L);
    when(orderService.getOrderByIdAndCompanyId(15L, 5L)).thenReturn(existing);
    when(productService.getProductByIdAndCompanyId(8L, 5L)).thenReturn(product);
    when(orderService.patchOrderForCompany(15L, update, 5L)).thenReturn(update);

    orderController.updateOrder(15L, update, List.of(8L), List.of(3), List.of(42.50),
        new ConcurrentModel(), new RedirectAttributesModelMap());

    assertThat(update.getOrderItems().get(0).getPreGstUnitPrice()).isEqualByComparingTo("42.50");
    assertThat(update.getOrderItems().get(0).getUnitPrice()).isEqualTo(42.5);
  }

  /** Rejects forged Product IDs outside the authenticated Company's catalog. */
  @Test
  void saveOrder_foreignCompanyProduct_returnsValidationErrorWithoutSaving() {
    Order order = new Order();
    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(5L);
    when(productService.getProductByIdAndCompanyId(8L, 5L)).thenReturn(null);
    Model model = new ConcurrentModel();

    String view = orderController.saveOrder(order, List.of(8L), List.of(1), List.of(10.0), model,
        new RedirectAttributesModelMap());

    assertThat(view).isEqualTo("orders/form");
    assertThat(model.getAttribute("error"))
        .isEqualTo("Selected product was not found for this company.");
    assertThat(order.getOrderItems()).isEmpty();
    org.mockito.Mockito.verify(orderService, org.mockito.Mockito.never())
        .createOrderWithCompany(any(), anyLong());
  }

  /** Falls back to catalog pricing for zero or missing GST when the form has no price. */
  @Test
  void saveOrder_zeroOrMissingGst_usesPreGstCatalogPrice() {
    for (Product product : List.of(product(8L, "0.00", "70.00"), product(9L, null, "80.00"))) {
      Order order = new Order();
      Long productId = product.getId();
      when(securityContextHelper.getCompanyIdFromContext()).thenReturn(5L);
      when(productService.getProductByIdAndCompanyId(productId, 5L)).thenReturn(product);
      when(orderService.createOrderWithCompany(order, 5L)).thenReturn(order);

      orderController.saveOrder(order, List.of(productId), List.of(1), Arrays.asList((Double) null),
          new ConcurrentModel(), new RedirectAttributesModelMap());

      assertThat(order.getOrderItems().get(0).getPreGstUnitPrice())
          .isEqualByComparingTo(product.getPreGstPrice());
    }
  }

  /** Builds a Product fixture with its persisted tenant and price metadata. */
  private Product product(Long id, String gst, String price) {
    Product product = new Product();
    product.setId(id);
    product.setName("Widget");
    product.setGstPercentage(gst == null ? null : new BigDecimal(gst));
    product.setPreGstPrice(new BigDecimal(price));
    return product;
  }

  @Test
  void saveOrder_createFailure_returnsFormWithError() {
    Order order = new Order();
    order.setProductName("Widget");
    Model model = new ConcurrentModel();
    RedirectAttributes redirectAttributes = new RedirectAttributesModelMap();
    List<Client> clients = List.of(new Client());

    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(5L);
    doThrow(new IllegalArgumentException("Product name cannot be null")).when(orderService)
        .createOrderWithCompany(order, 5L);
    when(clientService.getClientsByCompanyId(5L)).thenReturn(clients);

    String view = orderController.saveOrder(order, null, null, null, model, redirectAttributes);

    assertThat(view).isEqualTo("orders/form");
    assertThat(model.getAttribute("error")).isEqualTo("Product name cannot be null");
    assertThat(model.getAttribute("order")).isEqualTo(order);
    assertThat(model.getAttribute("clients")).isEqualTo(clients);
    assertThat(model.getAttribute("statuses")).isEqualTo(Arrays.asList(OrderStatus.values()));
  }

  @Test
  void saveOrder_withDeliveryDateBeforeOrderDate_returnsFormWithDateValidationError() {
    Order order = new Order();
    order.setOrderDate(LocalDate.of(2026, 3, 27));
    order.setDeliveryDate(LocalDate.of(2026, 3, 26));
    Model model = new ConcurrentModel();
    RedirectAttributes redirectAttributes = new RedirectAttributesModelMap();
    List<Client> clients = List.of(new Client());

    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(5L);
    doThrow(new IllegalArgumentException("Delivery date must be on or after order date."))
        .when(orderService).createOrderWithCompany(order, 5L);
    when(clientService.getClientsByCompanyId(5L)).thenReturn(clients);

    String view = orderController.saveOrder(order, null, null, null, model, redirectAttributes);

    assertThat(view).isEqualTo("orders/form");
    assertThat(model.getAttribute("error"))
        .isEqualTo("Delivery date must be on or after order date.");
    assertThat(model.getAttribute("dateError"))
        .isEqualTo("Delivery date must be on or after order date.");
  }

  @Test
  void saveOrder_unauthenticatedState_redirectsToLogin() {
    Order order = new Order();
    Model model = new ConcurrentModel();
    RedirectAttributes redirectAttributes = new RedirectAttributesModelMap();

    when(securityContextHelper.getCompanyIdFromContext())
        .thenThrow(new IllegalStateException("Not authenticated"));

    String view = orderController.saveOrder(order, null, null, null, model, redirectAttributes);

    assertThat(view).isEqualTo("redirect:/login");
  }

  @Test
  void updateOrder_success_redirectsToOrdersWithFlashMessage() {
    Order existingOrder = new Order();
    existingOrder.setId(15L);
    Order updatedOrder = new Order();
    updatedOrder.setId(15L);
    updatedOrder.setProductName("Updated Widget");
    RedirectAttributes redirectAttributes = new RedirectAttributesModelMap();

    Model model = new ConcurrentModel();
    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(5L);
    when(orderService.getOrderByIdAndCompanyId(15L, 5L)).thenReturn(existingOrder);
    when(orderService.patchOrderForCompany(15L, updatedOrder, 5L)).thenReturn(updatedOrder);

    String view =
        orderController.updateOrder(15L, updatedOrder, null, null, null, model, redirectAttributes);

    assertThat(view).isEqualTo("redirect:/orders");
    assertThat(redirectAttributes.getFlashAttributes().get("message"))
        .isEqualTo("Order updated successfully");
    verify(orderService).patchOrderForCompany(15L, updatedOrder, 5L);
  }

  @Test
  void updateOrder_logsAuditUsingPreUpdateSnapshot() {
    Order existingOrder = new Order();
    existingOrder.setId(15L);
    existingOrder.setPoOrderNo("PO-OLD");
    existingOrder.setOrderNote("Old note");
    existingOrder.setStatus(OrderStatus.CREATED);

    Client existingClient = new Client();
    existingClient.setId(3L);
    existingClient.setName("OLD CLIENT");
    existingOrder.setClient(existingClient);

    Order updatedOrder = new Order();
    updatedOrder.setId(15L);
    updatedOrder.setPoOrderNo("PO-NEW");
    updatedOrder.setOrderNote("New note");
    updatedOrder.setStatus(OrderStatus.DISPATCHED);
    updatedOrder.setClient(existingClient);

    User actor = new User();
    actor.setUsername("admin1");
    actor.setFirstName("Ava");
    actor.setLastName("Shah");

    RedirectAttributes redirectAttributes = new RedirectAttributesModelMap();
    Model model = new ConcurrentModel();
    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(5L);
    when(securityContextHelper.getUserFromContext()).thenReturn(actor);
    when(orderService.getOrderByIdAndCompanyId(15L, 5L)).thenReturn(existingOrder);
    when(orderService.patchOrderForCompany(15L, updatedOrder, 5L)).thenReturn(updatedOrder);

    String view =
        orderController.updateOrder(15L, updatedOrder, null, null, null, model, redirectAttributes);

    assertThat(view).isEqualTo("redirect:/orders");

    ArgumentCaptor<Order> beforeCaptor = ArgumentCaptor.forClass(Order.class);
    ArgumentCaptor<Order> afterCaptor = ArgumentCaptor.forClass(Order.class);
    verify(orderActivityService).logUpdated(beforeCaptor.capture(), afterCaptor.capture(),
        org.mockito.ArgumentMatchers.eq("admin1"), org.mockito.ArgumentMatchers.eq("Ava Shah"),
        org.mockito.ArgumentMatchers.eq(5L));

    Order before = beforeCaptor.getValue();
    Order after = afterCaptor.getValue();
    assertThat(before).isNotSameAs(existingOrder);
    assertThat(before.getPoOrderNo()).isEqualTo("PO-OLD");
    assertThat(before.getOrderNote()).isEqualTo("Old note");
    assertThat(before.getStatus()).isEqualTo(OrderStatus.CREATED);
    assertThat(after.getPoOrderNo()).isEqualTo("PO-NEW");
    assertThat(after.getOrderNote()).isEqualTo("New note");
    assertThat(after.getStatus()).isEqualTo(OrderStatus.DISPATCHED);
  }

  @Test
  void updateOrder_whenOrderNotFound_redirectsToOrdersWithError() {
    Order updatedOrder = new Order();
    RedirectAttributes redirectAttributes = new RedirectAttributesModelMap();
    Model model = new ConcurrentModel();

    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(5L);
    when(orderService.getOrderByIdAndCompanyId(15L, 5L)).thenReturn(null);

    String view =
        orderController.updateOrder(15L, updatedOrder, null, null, null, model, redirectAttributes);

    assertThat(view).isEqualTo("redirect:/orders");
    assertThat(redirectAttributes.getFlashAttributes().get("error")).isEqualTo("Order not found.");
  }

  @Test
  void deleteOrder_success_redirectsToOrdersWithFlashMessage() {
    RedirectAttributes redirectAttributes = new RedirectAttributesModelMap();
    when(passwordVerificationService.verifyCurrentUserPassword("correct")).thenReturn(true);

    String view = orderController.deleteOrder(25L, "correct", redirectAttributes);

    assertThat(view).isEqualTo("redirect:/orders");
    assertThat(redirectAttributes.getFlashAttributes().get("message"))
        .isEqualTo("Order deleted successfully");
    verify(orderService).deleteOrder(25L);
  }

  @Test
  void deleteOrder_wrongPassword_doesNotDeleteAndReturnsError() {
    RedirectAttributes redirectAttributes = new RedirectAttributesModelMap();
    when(passwordVerificationService.verifyCurrentUserPassword("wrong")).thenReturn(false);

    String view = orderController.deleteOrder(25L, "wrong", redirectAttributes);

    assertThat(view).isEqualTo("redirect:/orders");
    assertThat(redirectAttributes.getFlashAttributes().get("error"))
        .isEqualTo("Incorrect password. Order was not deleted.");
  }

  @Test
  void showEditForm_success_returnsFormWithOrderAndClients() {
    Order order = new Order();
    order.setId(15L);
    order.setProductName("Widget");
    List<Client> clients = List.of(new Client());

    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(5L);
    when(orderService.getOrderByIdAndCompanyId(15L, 5L)).thenReturn(order);
    when(clientService.getClientsByCompanyId(5L)).thenReturn(clients);

    Model model = new ConcurrentModel();
    String view = orderController.showEditForm(15L, model);

    assertThat(view).isEqualTo("orders/form");
    assertThat(model.getAttribute("order")).isEqualTo(order);
    assertThat(model.getAttribute("clients")).isEqualTo(clients);
    assertThat(model.getAttribute("statuses")).isEqualTo(Arrays.asList(OrderStatus.values()));
  }

  @Test
  void showEditForm_orderNotFound_redirectsToOrders() {
    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(5L);
    when(orderService.getOrderByIdAndCompanyId(999L, 5L)).thenReturn(null);

    Model model = new ConcurrentModel();
    String view = orderController.showEditForm(999L, model);

    assertThat(view).isEqualTo("redirect:/orders");
  }

  @Test
  void duplicateOrder_success_returnsFormWithNewOrderData() {
    Order existingOrder = new Order();
    existingOrder.setId(15L);
    Client client = new Client();
    client.setId(3L);
    client.setName("Acme Corp");
    existingOrder.setClient(client);
    existingOrder.setProductName("Widget");
    existingOrder.setQuantity(10);
    existingOrder.setTotalAmount(100.0);
    existingOrder.setPoOrderNo("PO-001");
    existingOrder.setOrderDate(LocalDate.now());
    existingOrder.setDeliveryDate(LocalDate.now().plusDays(30));
    existingOrder.setOrderNote("Rush order");
    existingOrder.setStatus(OrderStatus.CREATED);

    List<Client> clients = List.of(new Client());

    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(5L);
    when(orderService.getOrderByIdAndCompanyId(15L, 5L)).thenReturn(existingOrder);
    when(clientService.getClientsByCompanyId(5L)).thenReturn(clients);

    Model model = new ConcurrentModel();
    String view = orderController.duplicateOrder(15L, model);

    assertThat(view).isEqualTo("orders/form");
    Order newOrder = (Order) model.getAttribute("order");
    assertThat(newOrder.getClient()).isNotNull();
    assertThat(newOrder.getClient().getName()).isEqualTo("Acme Corp");
    assertThat(newOrder.getClient()).isEqualTo(client);
    assertThat(newOrder.getProductName()).isEqualTo("Widget");
    assertThat(newOrder.getQuantity()).isEqualTo(10);
    assertThat(newOrder.getTotalAmount()).isEqualTo(100.0);
    assertThat(newOrder.getPoOrderNo()).isEqualTo("PO-001");
    assertThat(newOrder.getOrderNote()).isEqualTo("Rush order");
    assertThat(newOrder.getStatus()).isEqualTo(OrderStatus.CREATED);
    assertThat(newOrder.getId()).isNull();
    assertThat(newOrder.getOrderDate()).isEqualTo(LocalDate.now());
  }

  @Test
  void duplicateOrder_orderNotFound_redirectsToOrders() {
    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(5L);
    when(orderService.getOrderByIdAndCompanyId(999L, 5L)).thenReturn(null);

    Model model = new ConcurrentModel();
    String view = orderController.duplicateOrder(999L, model);

    assertThat(view).isEqualTo("redirect:/orders");
  }
}

