package com.example.ordermanager.dashboard.controller;

import com.example.ordermanager.dashboard.dto.DashboardOrderDTO;
import com.example.ordermanager.order.entity.OrderStatus;
import com.example.ordermanager.order.service.OrderService;
import com.example.ordermanager.payment.service.PaymentService;
import com.example.ordermanager.payment.service.PaymentService.PaymentReminderInfo;
import com.example.ordermanager.user.entity.User;
import com.example.ordermanager.utils.SecurityContextHelper;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

@Controller
public class DashboardController {

  private final OrderService orderService;
  private final PaymentService paymentService;
  private final SecurityContextHelper securityContextHelper;

  /** Wires tenant-scoped dashboard data and authenticated-user services. */
  public DashboardController(OrderService orderService, PaymentService paymentService,
      SecurityContextHelper securityContextHelper) {
    this.orderService = orderService;
    this.paymentService = paymentService;
    this.securityContextHelper = securityContextHelper;
  }

  /**
   * Renders the tenant dashboard from a lightweight projection and reuses it for urgent notices.
   */
  @GetMapping("/dashboard")
  public String dashboard(@RequestParam(required = false) String startDate,
      @RequestParam(required = false) String endDate, Model model) {
    Long companyId = securityContextHelper.getCompanyIdFromContext();

    boolean hasStart = startDate != null && !startDate.isBlank();
    boolean hasEnd = endDate != null && !endDate.isBlank();
    LocalDate start = hasStart ? LocalDate.parse(startDate) : LocalDate.now().minusMonths(1);
    LocalDate end = hasEnd ? LocalDate.parse(endDate) : LocalDate.now();
    if (hasStart != hasEnd) {
      model.addAttribute("filterError", "Enter both start and end dates, or clear both dates.");
      start = LocalDate.now().minusMonths(1);
      end = LocalDate.now();
    }
    if (start.isAfter(end)) {
      model.addAttribute("filterError", "Start date must be on or before end date.");
      start = LocalDate.now().minusMonths(1);
      end = LocalDate.now();
    }

    List<OrderStatus> statuses = Arrays.asList(OrderStatus.values());
    model.addAttribute("statuses", statuses);
    model.addAttribute("startDate", start);
    model.addAttribute("endDate", end);

    List<DashboardOrderDTO> orders =
        orderService.getDashboardOrdersByCompanyIdAndDateRange(companyId, start, end);
    model.addAttribute("orders", orders);

    User currentUser = securityContextHelper.getUserFromContext();
    PaymentReminderInfo reminder = "ADMIN".equalsIgnoreCase(currentUser.getRole())
        ? paymentService.getPaymentReminderInfo(companyId)
        : new PaymentReminderInfo(false, 0, 0, null, null);
    model.addAttribute("paymentReminder", reminder);

    var urgentOrderNotifications = orderService.getUrgentDashboardOrders(orders).stream()
        .map(order -> Map.of("id", order.getId(), "customerName", order.getCustomerName(),
            "productName", order.getDisplayProductSummary(), "quantity",
            order.getDisplayQuantitySummary(), "deliveryDate", order.getDeliveryDate().toString()))
        .toList();
    model.addAttribute("urgentOrders", urgentOrderNotifications);

    return "dashboard";
  }

}
