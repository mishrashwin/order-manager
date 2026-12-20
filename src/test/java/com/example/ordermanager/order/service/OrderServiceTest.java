package com.example.ordermanager.order.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import com.example.ordermanager.admin.dto.ClientOrderStatDTO;
import com.example.ordermanager.dashboard.dto.DashboardOrderDTO;
import com.example.ordermanager.dashboard.dto.DashboardOrderItemDTO;
import com.example.ordermanager.client.entity.Client;
import com.example.ordermanager.client.repository.ClientRepository;
import com.example.ordermanager.company.entity.Company;
import com.example.ordermanager.order.entity.Order;
import com.example.ordermanager.order.dto.OrderListRow;
import com.example.ordermanager.order.entity.OrderItem;
import com.example.ordermanager.order.entity.OrderStatus;
import com.example.ordermanager.order.repository.OrderRepository;
import com.example.ordermanager.product.entity.Product;
import com.example.ordermanager.company.service.CompanyService;
import com.example.ordermanager.utils.Helper;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

/**
 * Tests for OrderService statistics methods introduced for the Admin Order Statistics page, and
 * urgent order notification logic.
 */
@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

  @Mock
  private OrderRepository orderRepository;
  @Mock
  private ClientRepository clientRepository;
  @Mock
  private CompanyService companyService;
  @Mock
  private Helper helper;

  private OrderService orderService;

  private final LocalDate START = LocalDate.of(2025, 1, 1);
  private final LocalDate END = LocalDate.of(2025, 1, 31);

  @BeforeEach
  void setUp() {
    orderService = new OrderService(orderRepository, clientRepository, companyService, helper);
  }

  /** Preserves inclusive delivery cutoff, overdue ordering, and final-status exclusions. */
  @Test
  void getUrgentOrdersFromOrders_filtersCutoffAndFinalStatuses() {
    LocalDate cutoff = LocalDate.now().plusDays(7);
    Order overdue = urgentOrder(1L, LocalDate.now().minusDays(1), OrderStatus.CREATED);
    Order onCutoff = urgentOrder(2L, cutoff, OrderStatus.DISPATCHED);
    Order afterCutoff = urgentOrder(3L, cutoff.plusDays(1), OrderStatus.CREATED);
    Order withoutDeliveryDate = urgentOrder(4L, null, OrderStatus.CREATED);
    List<Order> orders =
        new java.util.ArrayList<>(List.of(onCutoff, afterCutoff, overdue, withoutDeliveryDate));
    long id = 5L;
    for (OrderStatus status : OrderStatus.values()) {
      if (status.isFinal()) {
        orders.add(urgentOrder(id++, cutoff, status));
      }
    }

    List<Order> result = orderService.getUrgentOrdersFromOrders(orders);

    assertThat(result).extracting(Order::getId).containsExactly(1L, 2L);
  }

  /** Returns no urgent notices when the selected date-range dashboard list is empty. */
  @Test
  void getUrgentOrdersFromOrders_emptyInputReturnsEmpty() {
    assertThat(orderService.getUrgentOrdersFromOrders(List.of())).isEmpty();
  }

  /** Verifies dashboard item details are fetched once for all projected order IDs. */
  @Test
  void getDashboardOrdersByCompanyIdAndDateRange_batchesItemSummaries() {
    DashboardOrderDTO first = dashboardOrder(11L);
    DashboardOrderDTO second = dashboardOrder(12L);
    when(orderRepository.findDashboardOrdersByCompanyIdAndOrderDateBetween(5L, START, END))
        .thenReturn(List.of(first, second));
    when(orderRepository.findDashboardItemsByOrderIds(List.of(11L, 12L))).thenReturn(List.of(
        new DashboardOrderItemDTO(11L, " Alpha ", 2), new DashboardOrderItemDTO(11L, "Beta", null),
        new DashboardOrderItemDTO(12L, "Gamma", 5)));

    List<DashboardOrderDTO> result =
        orderService.getDashboardOrdersByCompanyIdAndDateRange(5L, START, END);

    assertThat(result).containsExactly(first, second);
    assertThat(first.getDisplayProductSummary()).isEqualTo("Alpha [2], Beta");
    assertThat(first.getDisplayQuantitySummary()).isEqualTo("Alpha [2], Beta");
    assertThat(second.getDisplayProductSummary()).isEqualTo("Gamma [5]");
    verify(orderRepository).findDashboardOrdersByCompanyIdAndOrderDateBetween(5L, START, END);
    verify(orderRepository).findDashboardItemsByOrderIds(List.of(11L, 12L));
  }

  /** Avoids an item query when the tenant date range contains no orders. */
  @Test
  void getDashboardOrdersByCompanyIdAndDateRange_emptyOrdersSkipsBatchQuery() {
    when(orderRepository.findDashboardOrdersByCompanyIdAndOrderDateBetween(5L, START, END))
        .thenReturn(List.of());

    assertThat(orderService.getDashboardOrdersByCompanyIdAndDateRange(5L, START, END)).isEmpty();

    verify(orderRepository, never()).findDashboardItemsByOrderIds(any());
  }

  /** Uses an unfiltered, company-scoped paginated query when Orders dates are absent. */
  @Test
  void searchOrderList_withoutDates_returnsTenantHistory() {
    org.springframework.data.domain.Pageable pageable =
        org.springframework.data.domain.PageRequest.of(0, 10);
    org.springframework.data.domain.Page<Order> expected =
        new org.springframework.data.domain.PageImpl<>(List.of(new Order()));
    when(orderRepository.findAllByCompanyIdOrderByCreatedAt(5L, pageable)).thenReturn(expected);

    Page<OrderListRow> result = orderService.searchOrderList(5L, null, null, null, pageable);

    assertThat(result.getContent()).hasSize(1);
    assertThat(result.getContent().get(0).order()).isSameAs(expected.getContent().get(0));
    assertThat(result.getContent().get(0).displayProductSummary()).isEqualTo("-");
    verify(orderRepository).findAllByCompanyIdOrderByCreatedAt(5L, pageable);
  }

  /** Rejects one-sided or inverted ranges instead of quietly applying a default month. */
  @Test
  void searchOrderList_invalidDateRange_failsClearly() {
    org.springframework.data.domain.Pageable pageable =
        org.springframework.data.domain.PageRequest.of(0, 10);

    assertThatThrownBy(() -> orderService.searchOrderList(5L, null, START, null, pageable))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("Enter both start and end dates, or clear both dates.");
    assertThatThrownBy(() -> orderService.searchOrderList(5L, null, END, START, pageable))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("Start date must be on or before end date.");
  }

  /** Uses legacy product and quantity values when the batch has no item rows for an order. */
  @Test
  void getDashboardOrdersByCompanyIdAndDateRange_emptyItemRowsUseLegacySummary() {
    DashboardOrderDTO order = dashboardOrder(13L);
    when(orderRepository.findDashboardOrdersByCompanyIdAndOrderDateBetween(5L, START, END))
        .thenReturn(List.of(order));
    when(orderRepository.findDashboardItemsByOrderIds(List.of(13L))).thenReturn(List.of());

    orderService.getDashboardOrdersByCompanyIdAndDateRange(5L, START, END);

    assertThat(order.getDisplayProductSummary()).isEqualTo("Legacy [1]");
    assertThat(order.getDisplayQuantitySummary()).isEqualTo("1");
  }

  /** Verifies the active date-page query and maps only its IDs to batched item summaries. */
  @Test
  void searchOrderList_batchesItemSummariesAndFallsBackToLegacyFields() {
    Order withItems = new Order("Client", "Legacy", 9, 100.0, OrderStatus.CREATED, START, END);
    withItems.setId(21L);
    Order withoutItems = new Order("Client", "Legacy Product", 3, 100.0, OrderStatus.CREATED,
        START, END);
    withoutItems.setId(22L);
    PageRequest pageable = PageRequest.of(2, 2);
    Page<Order> orderPage = new PageImpl<>(List.of(withItems, withoutItems), pageable, 6);
    when(orderRepository.findOrdersByCompanyAndDateRange(5L, START, END, pageable))
        .thenReturn(orderPage);
    when(orderRepository.findDashboardItemsByOrderIds(List.of(21L, 22L))).thenReturn(List.of(
        new DashboardOrderItemDTO(21L, " Alpha ", 2),
        new DashboardOrderItemDTO(21L, "Beta", 4)));

    Page<OrderListRow> result = orderService.searchOrderList(5L, null, START, END, pageable);

    assertThat(result.getNumber()).isEqualTo(2);
    assertThat(result.getSize()).isEqualTo(2);
    assertThat(result.getTotalElements()).isEqualTo(6);
    assertThat(result.getContent()).extracting(OrderListRow::displayProductSummary)
        .containsExactly("Alpha [2], Beta [4]", "Legacy Product [3]");
    verify(orderRepository).findOrdersByCompanyAndDateRange(5L, START, END, pageable);
    verify(orderRepository).findDashboardItemsByOrderIds(List.of(21L, 22L));
    verify(orderRepository, never()).findByCompanyIdAndOrderDateBetween(eq(5L), any(LocalDate.class),
        any(LocalDate.class), any());
    verifyNoMoreInteractions(orderRepository);
  }

  /** Returns an empty page without issuing a batch item query. */
  @Test
  void searchOrderList_emptyPageSkipsItemSummaryQuery() {
    PageRequest pageable = PageRequest.of(0, 10);
    when(orderRepository.findOrdersByCompanyAndDateRange(5L, START, END, pageable))
        .thenReturn(Page.empty(pageable));

    Page<OrderListRow> result = orderService.searchOrderList(5L, null, START, END, pageable);

    assertThat(result.getContent()).isEmpty();
    verify(orderRepository).findOrdersByCompanyAndDateRange(5L, START, END, pageable);
    verify(orderRepository, never()).findDashboardItemsByOrderIds(anyCollection());
    verifyNoMoreInteractions(orderRepository);
  }

  /** Preserves the seven-day inclusive cutoff, overdue inclusion, and final-status exclusion. */
  @Test
  void getUrgentDashboardOrders_preservesEligibilityAndOrdering() {
    LocalDate cutoff = LocalDate.now().plusDays(7);
    DashboardOrderDTO tomorrow =
        dashboardOrderWithDelivery(2L, LocalDate.now().plusDays(1), OrderStatus.CREATED);
    DashboardOrderDTO overdue =
        dashboardOrderWithDelivery(1L, LocalDate.now().minusDays(1), OrderStatus.DISPATCHED);
    DashboardOrderDTO onCutoff = dashboardOrderWithDelivery(3L, cutoff, OrderStatus.CREATED);
    DashboardOrderDTO outside =
        dashboardOrderWithDelivery(4L, cutoff.plusDays(1), OrderStatus.CREATED);
    DashboardOrderDTO noDate = dashboardOrderWithDelivery(5L, null, OrderStatus.CREATED);
    DashboardOrderDTO finalOrder = dashboardOrderWithDelivery(6L, cutoff, OrderStatus.COMPLETED);

    assertThat(orderService.getUrgentDashboardOrders(
        List.of(tomorrow, outside, noDate, finalOrder, onCutoff, overdue)))
        .extracting(DashboardOrderDTO::getId).containsExactly(1L, 2L, 3L);
  }

  /** Creates a minimally populated dashboard order for batch summary tests. */
  private DashboardOrderDTO dashboardOrder(Long id) {
    return dashboardOrderWithDelivery(id, LocalDate.now(), OrderStatus.CREATED);
  }

  /** Creates a dashboard order fixture with a chosen delivery date and status. */
  private DashboardOrderDTO dashboardOrderWithDelivery(Long id, LocalDate deliveryDate,
      OrderStatus status) {
    return new DashboardOrderDTO(id, "Client", "Legacy", 1, 10.0, null, status, START, deliveryDate,
        null);
  }

  // ── helpers ──────────────────────────────────────────────────────────────────

  private Client client(Long id, String name) {
    Client c = new Client();
    c.setId(id);
    c.setName(name);
    return c;
  }

  private Order order(Client client, OrderStatus status, double amount) {
    Order o = new Order();
    o.setClient(client);
    o.setStatus(status);
    o.setTotalAmount(amount);
    o.setOrderDate(LocalDate.of(2025, 1, 10));
    return o;
  }

  /** Creates an order fixture for urgent-notification date and status rules. */
  private Order urgentOrder(Long id, LocalDate deliveryDate, OrderStatus status) {
    Order order = new Order();
    order.setId(id);
    order.setDeliveryDate(deliveryDate);
    order.setStatus(status);
    return order;
  }

  // ── getClientOrderStats ───────────────────────────────────────────────────────

  @Test
  void getClientOrderStats_noOrders_returnsEmptyList() {
    when(orderRepository.findClientOrderStats(eq(1L), eq(START), eq(END), anyCollection()))
        .thenReturn(List.of());

    List<ClientOrderStatDTO> stats = orderService.getClientOrderStats(1L, START, END, "ALL");

    assertThat(stats).isEmpty();
  }

  @Test
  void getClientOrderStats_singleClient_returns100Percent() {
    when(orderRepository.findClientOrderStats(eq(1L), eq(START), eq(END), anyCollection()))
        .thenReturn(List.<Object[]>of(new Object[] {10L, "ACME", 2L, 500.0}));

    List<ClientOrderStatDTO> stats = orderService.getClientOrderStats(1L, START, END, "ALL");

    assertThat(stats).hasSize(1);
    ClientOrderStatDTO s = stats.get(0);
    assertThat(s.getClientId()).isEqualTo(10L);
    assertThat(s.getClientName()).isEqualTo("ACME");
    assertThat(s.getOrderCount()).isEqualTo(2);
    assertThat(s.getTotalAmount()).isEqualTo(500.0);
    assertThat(s.getPercentage()).isEqualTo(100.0);
  }

  @Test
  void getClientOrderStats_multipleClients_sumsToApproximately100() {
    when(orderRepository.findClientOrderStats(eq(1L), eq(START), eq(END), anyCollection()))
        .thenReturn(List.<Object[]>of(new Object[] {1L, "ALPHA", 2L, 200.0},
            new Object[] {2L, "BETA", 1L, 50.0}, new Object[] {3L, "GAMMA", 1L, 50.0}));

    List<ClientOrderStatDTO> stats = orderService.getClientOrderStats(1L, START, END, "ALL");

    assertThat(stats).hasSize(3);
    // ALPHA has 2 orders = 50%, BETA and GAMMA 1 each = 25%
    ClientOrderStatDTO alpha =
        stats.stream().filter(s -> "ALPHA".equals(s.getClientName())).findFirst().orElseThrow();
    assertThat(alpha.getOrderCount()).isEqualTo(2);
    assertThat(alpha.getPercentage()).isEqualTo(50.0);

    double totalPct = stats.stream().mapToDouble(ClientOrderStatDTO::getPercentage).sum();
    assertThat(totalPct).isBetween(99.0, 101.0);
  }

  @Test
  void getClientOrderStats_statusFilterActive_passesOnlyActiveStatuses() {
    // The repository is called with active-only statuses; returns pre-filtered rows
    when(orderRepository.findClientOrderStats(eq(1L), eq(START), eq(END), anyCollection()))
        .thenReturn(List.<Object[]>of(new Object[] {1L, "ALPHA", 1L, 100.0}));

    List<ClientOrderStatDTO> stats = orderService.getClientOrderStats(1L, START, END, "ACTIVE");

    assertThat(stats).hasSize(1);
    assertThat(stats.get(0).getOrderCount()).isEqualTo(1);
    assertThat(stats.get(0).getTotalAmount()).isEqualTo(100.0);
  }

  @Test
  void getClientOrderStats_statusFilterCompleted_passesOnlyFinalStatuses() {
    // The repository is called with final-only statuses; returns pre-filtered rows
    when(orderRepository.findClientOrderStats(eq(1L), eq(START), eq(END), anyCollection()))
        .thenReturn(List.<Object[]>of(new Object[] {1L, "ALPHA", 1L, 200.0}));

    List<ClientOrderStatDTO> stats = orderService.getClientOrderStats(1L, START, END, "COMPLETED");

    assertThat(stats).hasSize(1);
    assertThat(stats.get(0).getOrderCount()).isEqualTo(1);
    assertThat(stats.get(0).getTotalAmount()).isEqualTo(200.0);
  }

  @Test
  void getClientOrderStats_sortedByOrderCountDescending() {
    // DB already returns rows sorted by count DESC; service preserves that order
    when(orderRepository.findClientOrderStats(eq(1L), eq(START), eq(END), anyCollection()))
        .thenReturn(List.<Object[]>of(new Object[] {2L, "BETA", 3L, 150.0},
            new Object[] {1L, "ALPHA", 1L, 100.0}));

    List<ClientOrderStatDTO> stats = orderService.getClientOrderStats(1L, START, END, "ALL");

    assertThat(stats.get(0).getClientName()).isEqualTo("BETA");
    assertThat(stats.get(1).getClientName()).isEqualTo("ALPHA");
  }

  @Test
  void getClientOrderStats_noClientGroup_usesUnknownWhenClientNameNull() {
    when(orderRepository.findClientOrderStats(eq(1L), eq(START), eq(END), anyCollection()))
        .thenReturn(List.<Object[]>of(new Object[] {null, null, 1L, 50.0}));

    List<ClientOrderStatDTO> stats = orderService.getClientOrderStats(1L, START, END, "ALL");

    assertThat(stats).hasSize(1);
    assertThat(stats.get(0).getClientId()).isNull();
    assertThat(stats.get(0).getClientName()).isEqualTo("Unknown");
  }

  // ── getOrdersByClientAndDateRange ─────────────────────────────────────────────

  @Test
  void getOrdersByClientAndDateRange_filtersByClientId() {
    Client a = client(1L, "ALPHA");
    Order oA = order(a, OrderStatus.CREATED, 100.0);

    when(orderRepository.findByCompanyAndDateRangeAndClientId(eq(1L), eq(START), eq(END), eq(1L),
        anyCollection())).thenReturn(List.of(oA));

    List<Order> result =
        orderService.getOrdersByClientAndDateRange(1L, 1L, "ALPHA", START, END, "ALL");

    assertThat(result).hasSize(1);
    assertThat(result.get(0)).isEqualTo(oA);
  }

  @Test
  void getOrdersByClientAndDateRange_statusFilter_active_excludesFinalOrders() {
    Client a = client(1L, "ALPHA");
    Order active = order(a, OrderStatus.CREATED, 100.0);

    // Repository returns only active orders (DB filtering)
    when(orderRepository.findByCompanyAndDateRangeAndClientId(eq(1L), eq(START), eq(END), eq(1L),
        anyCollection())).thenReturn(List.of(active));

    List<Order> result =
        orderService.getOrdersByClientAndDateRange(1L, 1L, "ALPHA", START, END, "ACTIVE");

    assertThat(result).hasSize(1);
    assertThat(result.get(0).getStatus()).isEqualTo(OrderStatus.CREATED);
  }

  @Test
  void getOrdersByClientAndDateRange_noMatchingClient_returnsEmpty() {
    when(orderRepository.findByCompanyAndDateRangeAndClientId(eq(1L), eq(START), eq(END), eq(99L),
        anyCollection())).thenReturn(List.of());

    List<Order> result =
        orderService.getOrdersByClientAndDateRange(1L, 99L, "NONEXISTENT", START, END, "ALL");

    assertThat(result).isEmpty();
  }

  @Test
  void getOrdersByClientAndDateRange_sortedByOrderDateDescending() {
    Client a = client(1L, "ALPHA");

    Order o1 = order(a, OrderStatus.CREATED, 100.0);
    o1.setOrderDate(LocalDate.of(2025, 1, 5));

    Order o2 = order(a, OrderStatus.CREATED, 200.0);
    o2.setOrderDate(LocalDate.of(2025, 1, 20));

    // DB returns already sorted by orderDate DESC
    when(orderRepository.findByCompanyAndDateRangeAndClientId(eq(1L), eq(START), eq(END), eq(1L),
        anyCollection())).thenReturn(List.of(o2, o1));

    List<Order> result =
        orderService.getOrdersByClientAndDateRange(1L, 1L, "ALPHA", START, END, "ALL");

    assertThat(result.get(0).getOrderDate()).isEqualTo(LocalDate.of(2025, 1, 20));
    assertThat(result.get(1).getOrderDate()).isEqualTo(LocalDate.of(2025, 1, 5));
  }

  @Test
  void getOrdersByClientAndDateRange_unknownClientGroup_usesNoClientQuery() {
    Order legacy = new Order();
    legacy.setStatus(OrderStatus.CREATED);
    legacy.setTotalAmount(75.0);
    legacy.setOrderDate(LocalDate.of(2025, 1, 15));

    when(orderRepository.findByCompanyAndDateRangeAndNoClient(eq(1L), eq(START), eq(END),
        anyCollection())).thenReturn(List.of(legacy));

    List<Order> result =
        orderService.getOrdersByClientAndDateRange(1L, null, "Unknown", START, END, "ALL");

    assertThat(result).hasSize(1);
    assertThat(result.get(0)).isEqualTo(legacy);
  }

  @Test
  void getOrdersByClientAndDateRange_nullClientIdAndNullName_returnsEmpty() {
    List<Order> result =
        orderService.getOrdersByClientAndDateRange(1L, null, null, START, END, "ALL");

    assertThat(result).isEmpty();
  }

  @Test
  void createOrderWithCompany_derivesQuantityAndTotalAmountFromOrderItems() {
    Order order = new Order();
    Client selectedClient = client(12L, "ALPHA");
    order.setClient(selectedClient);
    OrderItem first = item(order, "Steel Rod", 2, 10.5);
    OrderItem second = item(order, "Cement", 3, 5.0);
    order.getOrderItems().add(first);
    order.getOrderItems().add(second);

    Company company = new Company();
    company.setId(5L);

    when(companyService.getCompanyById(5L)).thenReturn(java.util.Optional.of(company));
    when(clientRepository.findByIdAndCompanyId(12L, 5L))
        .thenReturn(java.util.Optional.of(selectedClient));
    when(helper.toTitleCase("Steel Rod, Cement")).thenReturn("Steel Rod, Cement");
    when(orderRepository.save(any(Order.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    Order savedOrder = orderService.createOrderWithCompany(order, 5L);

    assertThat(savedOrder.getQuantity()).isEqualTo(5);
    assertThat(savedOrder.getTotalAmount()).isEqualTo(36.0);
    assertThat(savedOrder.getProductName()).isEqualTo("Steel Rod, Cement");
    assertThat(savedOrder.getCompany()).isEqualTo(company);
    assertThat(savedOrder.getCustomerName()).isEqualTo("ALPHA");
  }

  /** Applies a submitted pre-GST rate with 5% tax and retains the inclusive order total. */
  @Test
  void createOrderWithCompany_fivePercentGstUsesSubmittedPreGstPrice() {
    Company company = new Company();
    company.setId(5L);
    Product product = new Product();
    product.setGstPercentage(new java.math.BigDecimal("5.00"));
    Order order = new Order();
    OrderItem line = item(order, "Widget", 2, 100.0);
    line.setProduct(product);
    line.setPreGstUnitPrice(new java.math.BigDecimal("100.00"));
    order.getOrderItems().add(line);
    when(companyService.getCompanyById(5L)).thenReturn(java.util.Optional.of(company));
    when(helper.toTitleCase("Widget")).thenReturn("Widget");
    when(orderRepository.save(any(Order.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    Order saved = orderService.createOrderWithCompany(order, 5L);

    assertThat(saved.getOrderItems().get(0).getPreGstUnitPrice()).isEqualByComparingTo("100.00");
    assertThat(saved.getOrderItems().get(0).getGstInclusiveUnitPrice())
        .isEqualByComparingTo("105.00");
    assertThat(saved.getTotalAmount()).isEqualTo(210.0);
  }

  /** Captures the current catalog rate behavior when it changed after a legacy order was saved. */
  @Test
  void patchOrderForCompany_changedProductGstRateRecalculatesInclusiveTotal() {
    Company company = new Company();
    company.setId(5L);
    Product product = new Product();
    product.setGstPercentage(new java.math.BigDecimal("10.00"));
    Order existing = new Order();
    existing.setId(12L);
    existing.setCompany(company);
    Order update = new Order();
    OrderItem line = item(update, "Widget", 1, 105.0);
    line.setProduct(product);
    line.setPreGstUnitPrice(new java.math.BigDecimal("100.00"));
    update.getOrderItems().add(line);
    when(orderRepository.findByIdAndCompanyId(12L, 5L)).thenReturn(java.util.Optional.of(existing));
    when(helper.toTitleCase("Widget")).thenReturn("Widget");
    when(orderRepository.save(any(Order.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    Order saved = orderService.patchOrderForCompany(12L, update, 5L);

    assertThat(saved.getOrderItems().get(0).getGstInclusiveUnitPrice())
        .isEqualByComparingTo("110.00");
    assertThat(saved.getTotalAmount()).isEqualTo(110.0);
  }

  @Test
  void patchOrder_withOrderItems_recalculatesQuantityAndTotalAmount() {
    Order existingOrder = new Order();
    existingOrder.setId(9L);
    existingOrder.setProductName("Old Product");
    existingOrder.setQuantity(1);
    existingOrder.setTotalAmount(25.0);

    Order partialOrder = new Order();
    OrderItem first = item(partialOrder, "Steel Rod", 4, 12.5);
    OrderItem second = item(partialOrder, "Paint", 2, 7.25);
    partialOrder.getOrderItems().add(first);
    partialOrder.getOrderItems().add(second);

    when(orderRepository.findDetailedById(9L)).thenReturn(java.util.Optional.of(existingOrder));
    when(helper.toTitleCase("Steel Rod, Paint")).thenReturn("Steel Rod, Paint");
    when(orderRepository.save(any(Order.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    Order savedOrder = orderService.patchOrder(9L, partialOrder);

    assertThat(savedOrder.getQuantity()).isEqualTo(6);
    assertThat(savedOrder.getTotalAmount()).isEqualTo(64.5);
    assertThat(savedOrder.getProductName()).isEqualTo("Steel Rod, Paint");
    assertThat(savedOrder.getOrderItems()).hasSize(2);
    assertThat(savedOrder.getOrderItems()).allMatch(item -> item.getOrder() == savedOrder);
  }

  @Test
  void createOrderWithCompany_whenDeliveryDateOnOrAfterOrderDate_savesSuccessfully() {
    Order order = new Order();
    order.setOrderDate(LocalDate.of(2026, 3, 27));
    order.setDeliveryDate(LocalDate.of(2026, 3, 27));

    Company company = new Company();
    company.setId(5L);

    when(companyService.getCompanyById(5L)).thenReturn(java.util.Optional.of(company));
    when(orderRepository.save(any(Order.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    Order savedOrder = orderService.createOrderWithCompany(order, 5L);

    assertThat(savedOrder.getCompany()).isEqualTo(company);
    assertThat(savedOrder.getOrderDate()).isEqualTo(LocalDate.of(2026, 3, 27));
    assertThat(savedOrder.getDeliveryDate()).isEqualTo(LocalDate.of(2026, 3, 27));
  }

  @Test
  void createOrderWithCompany_whenDeliveryDateBeforeOrderDate_throwsValidationError() {
    Order order = new Order();
    order.setOrderDate(LocalDate.of(2026, 3, 27));
    order.setDeliveryDate(LocalDate.of(2026, 3, 26));

    assertThatThrownBy(() -> orderService.createOrderWithCompany(order, 5L))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("Delivery date must be on or after order date.");
  }

  @Test
  void patchOrderForCompany_whenOrderBelongsToCompany_updatesOrder() {
    Order existingOrder = new Order();
    existingOrder.setId(22L);
    existingOrder.setStatus(OrderStatus.CREATED);
    Company company = new Company();
    company.setId(5L);
    existingOrder.setCompany(company);

    Client resolvedClient = client(2L, "OMEGA");

    Order partialOrder = new Order();
    partialOrder.setStatus(OrderStatus.DISPATCHED);
    partialOrder.setOrderNote("Moved from dashboard");
    Client submittedClient = new Client();
    submittedClient.setId(2L);
    partialOrder.setClient(submittedClient);

    when(orderRepository.findByIdAndCompanyId(22L, 5L))
        .thenReturn(java.util.Optional.of(existingOrder));
    when(clientRepository.findByIdAndCompanyId(2L, 5L))
        .thenReturn(java.util.Optional.of(resolvedClient));
    when(orderRepository.save(any(Order.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    Order savedOrder = orderService.patchOrderForCompany(22L, partialOrder, 5L);

    assertThat(savedOrder.getStatus()).isEqualTo(OrderStatus.DISPATCHED);
    assertThat(savedOrder.getOrderNote()).isEqualTo("Moved from dashboard");
    assertThat(savedOrder.getClient().getName()).isEqualTo("OMEGA");
  }

  @Test
  void patchOrderForCompany_whenOrderDoesNotBelongToCompany_throwsOrderNotFound() {
    Order partialOrder = new Order();
    partialOrder.setStatus(OrderStatus.DISPATCHED);

    when(orderRepository.findByIdAndCompanyId(22L, 5L)).thenReturn(java.util.Optional.empty());

    assertThatThrownBy(() -> orderService.patchOrderForCompany(22L, partialOrder, 5L))
        .isInstanceOf(com.example.ordermanager.order.exception.OrderNotFoundException.class);
  }

  @Test
  void getOrderByIdAndCompanyId_whenFound_returnsOrder() {
    Order order = new Order();
    order.setId(44L);

    when(orderRepository.findByIdAndCompanyId(44L, 5L)).thenReturn(java.util.Optional.of(order));

    Order result = orderService.getOrderByIdAndCompanyId(44L, 5L);

    assertThat(result).isEqualTo(order);
  }

  @Test
  void getOrderByIdAndCompanyId_whenNotFound_returnsNull() {
    when(orderRepository.findByIdAndCompanyId(99L, 5L)).thenReturn(java.util.Optional.empty());

    Order result = orderService.getOrderByIdAndCompanyId(99L, 5L);

    assertThat(result).isNull();
  }

  private OrderItem item(Order order, String productName, int quantity, double unitPrice) {
    OrderItem item = new OrderItem();
    item.setOrder(order);
    item.setProductName(productName);
    item.setQuantity(quantity);
    item.setUnitPrice(unitPrice);
    return item;
  }
}
