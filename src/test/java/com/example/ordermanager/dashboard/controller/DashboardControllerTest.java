package com.example.ordermanager.dashboard.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.ordermanager.dashboard.dto.DashboardOrderDTO;
import com.example.ordermanager.dashboard.dto.DashboardOrderItemDTO;
import com.example.ordermanager.order.entity.Order;
import com.example.ordermanager.order.entity.OrderStatus;
import com.example.ordermanager.order.service.OrderService;
import com.example.ordermanager.payment.service.PaymentService;
import com.example.ordermanager.payment.service.PaymentService.PaymentReminderInfo;
import com.example.ordermanager.user.entity.User;
import com.example.ordermanager.utils.SecurityContextHelper;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ui.ConcurrentModel;
import org.springframework.ui.Model;

@ExtendWith(MockitoExtension.class)
class DashboardControllerTest {

  @Mock
  private OrderService orderService;
  @Mock
  private PaymentService paymentService;
  @Mock
  private SecurityContextHelper securityContextHelper;

  private DashboardController dashboardController;

  /** Creates the controller without a Company lookup dependency. */
  @BeforeEach
  void setUp() {
    dashboardController =
        new DashboardController(orderService, paymentService, securityContextHelper);
  }

  /** Ensures dashboard rendering leaves the navbar company name to global model advice. */
  @Test
  void dashboard_doesNotOverrideGlobalCompanyName() {
    LocalDate start = LocalDate.of(2026, 3, 1);
    LocalDate end = LocalDate.of(2026, 3, 31);

    DashboardOrderDTO inRange =
        urgentOrder(1L, LocalDate.of(2026, 3, 10), LocalDate.of(2026, 2, 28));
    List<DashboardOrderDTO> dashboardOrders = List.of(inRange);

    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(5L);
    when(securityContextHelper.getUserFromContext()).thenReturn(user("ADMIN"));
    when(paymentService.getPaymentReminderInfo(5L))
        .thenReturn(new PaymentReminderInfo(true, 4, 2026, "April 2026", new BigDecimal("999.00")));
    when(orderService.getDashboardOrdersByCompanyIdAndDateRange(5L, start, end))
        .thenReturn(dashboardOrders);
    when(orderService.getUrgentDashboardOrders(dashboardOrders)).thenReturn(dashboardOrders);

    Model model = new ConcurrentModel();
    String view = dashboardController.dashboard(start.toString(), end.toString(), model);

    assertThat(view).isEqualTo("dashboard");
    assertThat(model.asMap()).doesNotContainKey("companyName");
    assertThat(model.getAttribute("paymentReminder")).isNotNull();

    @SuppressWarnings("unchecked")
    List<Map<String, Object>> urgentOrders =
        (List<Map<String, Object>>) model.getAttribute("urgentOrders");

    assertThat(urgentOrders).hasSize(1);
    assertThat(urgentOrders.get(0).get("id")).isEqualTo(1L);
    assertThat(urgentOrders.get(0).get("productName")).isEqualTo("Product [2]");
    assertThat(urgentOrders.get(0).get("quantity")).isEqualTo("Product [2]");
    verify(orderService).getUrgentDashboardOrders(dashboardOrders);
  }

  /** Ensures orders on both inclusive selected-date boundaries are used for notifications. */
  @Test
  void dashboard_keepsOrdersAtSelectedDateRangeBoundaries() {
    LocalDate start = LocalDate.of(2026, 3, 1);
    LocalDate end = LocalDate.of(2026, 3, 31);
    DashboardOrderDTO onStart = urgentOrder(3L, start, LocalDate.now());
    DashboardOrderDTO onEnd = urgentOrder(4L, end, LocalDate.now().minusDays(1));
    List<DashboardOrderDTO> dashboardOrders = List.of(onStart, onEnd);

    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(7L);
    when(securityContextHelper.getUserFromContext()).thenReturn(user("ADMIN"));
    when(paymentService.getPaymentReminderInfo(7L))
        .thenReturn(new PaymentReminderInfo(false, 0, 0, null, null));
    when(orderService.getDashboardOrdersByCompanyIdAndDateRange(7L, start, end))
        .thenReturn(dashboardOrders);
    when(orderService.getUrgentDashboardOrders(dashboardOrders)).thenReturn(dashboardOrders);

    Model model = new ConcurrentModel();
    dashboardController.dashboard(start.toString(), end.toString(), model);

    @SuppressWarnings("unchecked")
    List<Map<String, Object>> urgentOrders =
        (List<Map<String, Object>>) model.getAttribute("urgentOrders");

    assertThat(urgentOrders).extracting(order -> order.get("id")).containsExactly(3L, 4L);
    verify(orderService).getDashboardOrdersByCompanyIdAndDateRange(7L, start, end);
    verify(orderService).getUrgentDashboardOrders(dashboardOrders);
  }

  /** Ensures an empty dashboard date range produces no urgent notifications. */
  @Test
  void dashboard_emptyDateRange_hasNoUrgentNotifications() {
    LocalDate today = LocalDate.now();
    LocalDate defaultStart = today.minusMonths(1);

    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(9L);
    when(securityContextHelper.getUserFromContext()).thenReturn(user("USER"));
    when(orderService.getDashboardOrdersByCompanyIdAndDateRange(9L, defaultStart, today))
        .thenReturn(List.of());
    when(orderService.getUrgentDashboardOrders(List.of())).thenReturn(List.of());

    Model model = new ConcurrentModel();
    dashboardController.dashboard(null, null, model);

    PaymentReminderInfo reminder = (PaymentReminderInfo) model.getAttribute("paymentReminder");
    assertThat(reminder).isNotNull();
    assertThat(reminder.active()).isFalse();
    assertThat(model.getAttribute("urgentOrders")).isEqualTo(List.of());
    verify(orderService).getUrgentDashboardOrders(List.of());
  }

  /** Rejects one-sided date filters and visibly restores the dashboard default range. */
  @Test
  void dashboard_partialDateRange_showsValidationAndUsesDefaultRange() {
    LocalDate today = LocalDate.now();
    LocalDate start = today.minusMonths(1);
    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(9L);
    when(securityContextHelper.getUserFromContext()).thenReturn(user("USER"));
    when(orderService.getDashboardOrdersByCompanyIdAndDateRange(9L, start, today))
        .thenReturn(List.of());
    when(orderService.getUrgentDashboardOrders(List.of())).thenReturn(List.of());

    Model model = new ConcurrentModel();
    dashboardController.dashboard(start.toString(), null, model);

    assertThat(model.getAttribute("filterError"))
        .isEqualTo("Enter both start and end dates, or clear both dates.");
    assertThat(model.getAttribute("startDate")).isEqualTo(start);
    assertThat(model.getAttribute("endDate")).isEqualTo(today);
    verify(orderService).getDashboardOrdersByCompanyIdAndDateRange(9L, start, today);
  }

  private User user(String role) {
    User user = new User();
    user.setRole(role);
    return user;
  }

  /** Creates a dashboard DTO with a batched item summary for notification assertions. */
  private DashboardOrderDTO urgentOrder(Long id, LocalDate orderDate, LocalDate deliveryDate) {
    DashboardOrderDTO order = new DashboardOrderDTO(id, "Customer", "Product", 1, 100.0, null,
        OrderStatus.CREATED, orderDate, deliveryDate, null);
    order.setItems(List.of(new DashboardOrderItemDTO(id, "Product", 2)));
    return order;
  }

  /** Confirms dashboard includes the shared navbar fragment that renders global companyName. */
  @Test
  void dashboardTemplateUsesSharedNavbarForGlobalCompanyName() throws IOException {
    String dashboardTemplate = Files.readString(
        Path.of("src", "main", "resources", "templates", "dashboard.html"), StandardCharsets.UTF_8);
    String navbarTemplate = Files.readString(
        Path.of("src", "main", "resources", "templates", "fragments", "unified-navbar.html"),
        StandardCharsets.UTF_8);

    assertThat(dashboardTemplate)
        .contains("th:replace=\"~{fragments/unified-navbar :: unified-navbar}\"");
    assertThat(navbarTemplate).contains("th:text=\"${companyName}\"");
    int resetStart = dashboardTemplate.indexOf("function resetDateRange()");
    int resetEnd = dashboardTemplate.indexOf("// Parse YYYY-MM-DD", resetStart);
    String resetFunction = dashboardTemplate.substring(resetStart, resetEnd);
    assertThat(resetFunction).contains("sessionStorage.removeItem('orders-dashboard-filters')");
    assertThat(resetFunction).contains("window.location.href = '/dashboard'");
    assertThat(resetFunction).doesNotContain("setMonth");
  }
}

