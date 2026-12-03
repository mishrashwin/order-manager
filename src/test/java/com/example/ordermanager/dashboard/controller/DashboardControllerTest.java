package com.example.ordermanager.dashboard.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.ordermanager.company.entity.Company;
import com.example.ordermanager.company.service.CompanyService;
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
import java.util.Optional;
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
  private CompanyService companyService;
  @Mock
  private PaymentService paymentService;
  @Mock
  private SecurityContextHelper securityContextHelper;

  private DashboardController dashboardController;

  @BeforeEach
  void setUp() {
    dashboardController = new DashboardController(orderService, companyService, paymentService,
        securityContextHelper);
  }

  /** Ensures the selected tenant date-range orders supply urgent notice rendering. */
  @Test
  void dashboard_derivesUrgentNoticesFromDateFilteredOrders() {
    LocalDate start = LocalDate.of(2026, 3, 1);
    LocalDate end = LocalDate.of(2026, 3, 31);

    DashboardOrderDTO inRange =
        urgentOrder(1L, LocalDate.of(2026, 3, 10), LocalDate.of(2026, 2, 28));
    List<DashboardOrderDTO> dashboardOrders = List.of(inRange);

    when(securityContextHelper.getCompanyIdFromContext()).thenReturn(5L);
    when(securityContextHelper.getUserFromContext()).thenReturn(user("ADMIN"));
    when(companyService.getCompanyById(5L)).thenReturn(Optional.of(company("ACME")));
    when(paymentService.getPaymentReminderInfo(5L))
        .thenReturn(new PaymentReminderInfo(true, 4, 2026, "April 2026", new BigDecimal("999.00")));
    when(orderService.getDashboardOrdersByCompanyIdAndDateRange(5L, start, end))
        .thenReturn(dashboardOrders);
    when(orderService.getUrgentDashboardOrders(dashboardOrders)).thenReturn(dashboardOrders);

    Model model = new ConcurrentModel();
    String view = dashboardController.dashboard(start.toString(), end.toString(), model);

    assertThat(view).isEqualTo("dashboard");
    assertThat(model.getAttribute("companyName")).isEqualTo("ACME");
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
    when(companyService.getCompanyById(7L)).thenReturn(Optional.of(company("BETA")));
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
    when(companyService.getCompanyById(9L)).thenReturn(Optional.of(company("GAMMA")));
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

  private Company company(String name) {
    Company company = new Company();
    company.setName(name);
    return company;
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
}

