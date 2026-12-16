package com.example.ordermanager.order.service;

import com.example.ordermanager.admin.dto.ClientOrderStatDTO;
import com.example.ordermanager.dashboard.dto.DashboardOrderDTO;
import com.example.ordermanager.dashboard.dto.DashboardOrderItemDTO;
import com.example.ordermanager.client.entity.Client;
import com.example.ordermanager.client.repository.ClientRepository;
import com.example.ordermanager.company.entity.Company;
import com.example.ordermanager.company.service.CompanyService;
import com.example.ordermanager.order.entity.Order;
import com.example.ordermanager.order.dto.OrderListRow;
import com.example.ordermanager.order.entity.OrderItem;
import com.example.ordermanager.order.entity.OrderStatus;
import com.example.ordermanager.order.exception.OrderNotFoundException;
import com.example.ordermanager.order.repository.OrderRepository;
import com.example.ordermanager.utils.Helper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class OrderService {

  private final OrderRepository orderRepository;
  private final ClientRepository clientRepository;
  private final CompanyService companyService;
  private final Helper helper;

  public OrderService(OrderRepository orderRepository, ClientRepository clientRepository,
      CompanyService companyService, Helper helper) {
    this.orderRepository = orderRepository;
    this.clientRepository = clientRepository;
    this.companyService = companyService;
    this.helper = helper;
  }

  /**
   * TENANT-AWARE: Get orders for a specific company filtered by date range
   *
   * @param companyId Company ID
   * @param startDate Start date (inclusive)
   * @param endDate End date (inclusive)
   * @return List of orders within the date range
   */
  public List<Order> getOrdersByCompanyIdAndDateRange(Long companyId, LocalDate startDate,
      LocalDate endDate) {
    return orderRepository.findByCompanyIdAndOrderDateBetween(companyId, startDate, endDate);
  }

  /** Returns dashboard projections with item summaries loaded by one batched query. */
  public List<DashboardOrderDTO> getDashboardOrdersByCompanyIdAndDateRange(Long companyId,
      LocalDate startDate, LocalDate endDate) {
    List<DashboardOrderDTO> orders = orderRepository
        .findDashboardOrdersByCompanyIdAndOrderDateBetween(companyId, startDate, endDate);
    if (orders.isEmpty())
      return orders;
    Map<Long, List<DashboardOrderItemDTO>> itemsByOrder = orderRepository
        .findDashboardItemsByOrderIds(orders.stream().map(DashboardOrderDTO::getId).toList())
        .stream().collect(Collectors.groupingBy(DashboardOrderItemDTO::getOrderId));
    orders.forEach(order -> order.setItems(itemsByOrder.get(order.getId())));
    return orders;
  }

  /**
   * TENANT-AWARE: Get paginated orders for a specific company
   *
   * @param companyId Company ID
   * @param pageable Pagination parameters
   * @return Page of orders
   */
  public Page<Order> getOrdersByCompanyId(Long companyId, Pageable pageable) {
    return orderRepository.findByCompanyId(companyId, pageable);
  }

  @Transactional(readOnly = true)
public Page<OrderListRow> searchOrderList(
    Long companyId,
    String search,
    LocalDate startDate,
    LocalDate endDate,
    Pageable pageable) {

  if ((startDate == null) != (endDate == null)) {
    throw new IllegalArgumentException(
        "Enter both start and end dates, or clear both dates.");
  }

  if (startDate != null && startDate.isAfter(endDate)) {
    throw new IllegalArgumentException(
        "Start date must be on or before end date.");
  }

  boolean hasSearch = search != null && !search.trim().isEmpty();

  Page<Order> page;

  if (startDate == null) {
    page = hasSearch
        ? orderRepository.searchOrdersWithoutDate(
            companyId, search.trim(), pageable)
        : orderRepository.findAllByCompanyIdOrderByCreatedAt(
            companyId, pageable);
  } else {
    page = hasSearch
        ? orderRepository.searchOrdersByDate(
            companyId, search.trim(), startDate, endDate, pageable)
        : orderRepository.findOrdersByCompanyAndDateRange(
            companyId, startDate, endDate, pageable);
  }

  if (page.isEmpty()) {
    return page.map(order -> new OrderListRow(order, "-"));
  }

  Map<Long, List<DashboardOrderItemDTO>> items =
      orderRepository.findDashboardItemsByOrderIds(
          page.getContent().stream()
              .map(Order::getId)
              .toList())
          .stream()
          .collect(Collectors.groupingBy(
              DashboardOrderItemDTO::getOrderId));

  return page.map(order -> {
    List<DashboardOrderItemDTO> orderItems =
        items.getOrDefault(order.getId(), List.of());

    String summary = orderItems.stream()
        .filter(item -> item.getProductName() != null)
        .map(item -> item.getQuantity() == null
            ? item.getProductName().trim()
            : item.getProductName().trim()
                + " [" + item.getQuantity() + "]")
        .filter(value -> !value.isBlank())
        .collect(Collectors.joining(", "));

    if (summary.isBlank()) {
      summary = order.getProductName() == null
              || order.getProductName().isBlank()
          ? "-"
          : order.getQuantity() == null
              ? order.getProductName()
              : order.getProductName()
                  + " [" + order.getQuantity() + "]";
    }

    return new OrderListRow(order, summary);
  });
}

  public Order createOrder(Order order) {
    validateOrderDates(order);
    if (order.getProductName() != null)
      order.setProductName(helper.toTitleCase(order.getProductName()));
    return orderRepository.save(order);
  }

  /**
   * TENANT-AWARE: Create order with company association The order is automatically assigned to the
   * authenticated user's company
   *
   * @param order Order entity
   * @param companyId Company ID
   */
  public Order createOrderWithCompany(Order order, Long companyId) {
    validateOrderDates(order);

    // Get company and assign to order
    Company company =
        companyService.getCompanyById(companyId).orElseThrow(() -> new IllegalArgumentException(
            "Company not found. Cannot create order without a company."));

    order.setCompany(company);
    resolveClientForCompany(order, companyId);

    // Sync legacy summary fields and derived total from order items if present
    syncDerivedFieldsFromItems(order);

    // Apply formatting to legacy productName field
    if (order.getProductName() != null)
      order.setProductName(helper.toTitleCase(order.getProductName()));

    return orderRepository.save(order);
  }

  public Order patchOrder(Long id, Order partialOrder) {
    return orderRepository.findDetailedById(id)
        .map(existingOrder -> applyPatch(existingOrder, partialOrder))
        .orElseThrow(() -> new OrderNotFoundException(id));
  }

  /**
   * TENANT-AWARE: Patch an order only if it belongs to the given company.
   */
  public Order patchOrderForCompany(Long id, Order partialOrder, Long companyId) {
    return orderRepository.findByIdAndCompanyId(id, companyId)
        .map(existingOrder -> applyPatch(existingOrder, partialOrder))
        .orElseThrow(() -> new OrderNotFoundException(id));
  }

  private void validateOrderDates(Order order) {
    if (order.getOrderDate() != null && order.getDeliveryDate() != null
        && order.getDeliveryDate().isBefore(order.getOrderDate())) {
      throw new IllegalArgumentException("Delivery date must be on or after order date.");
    }
  }


  public void deleteOrder(Long id) {
    if (!orderRepository.existsById(id)) {
      throw new OrderNotFoundException(id);
    }
    orderRepository.deleteById(id);
  }

  /**
   * Syncs the legacy productName and quantity fields from orderItems when items are present. This
   * keeps dashboard/list display working for orders with multiple products.
   */
  private void syncDerivedFieldsFromItems(Order order) {
    if (order.getOrderItems() == null || order.getOrderItems().isEmpty()) {
      return;
    }

    // Calculate GST-inclusive prices for order items that have pre-GST prices
    for (OrderItem item : order.getOrderItems()) {
      if (item.getPreGstUnitPrice() != null && item.getProduct() != null
          && item.getProduct().getGstPercentage() != null) {
        item.calculateGstInclusivePrice(item.getProduct().getGstPercentage());
      } else if (item.getPreGstUnitPrice() != null && item.getUnitPrice() != null) {
        // If we have pre-GST price but no GST percentage from product, use legacy unitPrice as
        // GST-inclusive
        item.setGstInclusiveUnitPrice(java.math.BigDecimal.valueOf(item.getUnitPrice()));
        item.setGstAmount(
            java.math.BigDecimal.valueOf(item.getUnitPrice()).subtract(item.getPreGstUnitPrice()));
      }
    }

    String names = order.getOrderItems().stream().map(OrderItem::getProductName)
        .filter(n -> n != null && !n.isEmpty()).collect(java.util.stream.Collectors.joining(", "));
    if (!names.isEmpty()) {
      order.setProductName(names);
    }

    int totalQty = order.getOrderItems().stream()
        .mapToInt(item -> item.getQuantity() != null ? item.getQuantity() : 0).sum();
    order.setQuantity(totalQty > 0 ? totalQty : null);

    double totalAmount = order.getOrderItems().stream().mapToDouble(item -> {
      int qty = item.getQuantity() != null ? item.getQuantity() : 0;
      // Use GST-inclusive unit price if available, otherwise fall back to legacy unitPrice
      double unitPrice =
          (item.getGstInclusiveUnitPrice() != null) ? item.getGstInclusiveUnitPrice().doubleValue()
              : (item.getUnitPrice() != null ? item.getUnitPrice() : 0.0);
      return qty * unitPrice;
    }).sum();
    order.setTotalAmount(totalAmount);
  }

  private Order applyPatch(Order existingOrder, Order partialOrder) {
    // Update client relationship first using a tenant-resolved Client entity.
    if (partialOrder.getClient() != null) {
      Long companyId =
          existingOrder.getCompany() != null ? existingOrder.getCompany().getId() : null;
      if (companyId == null) {
        throw new IllegalArgumentException("Order is missing company information.");
      }
      existingOrder.setClient(resolveClientForCompany(partialOrder.getClient(), companyId));
    }

    // Update order items if provided
    if (partialOrder.getOrderItems() != null && !partialOrder.getOrderItems().isEmpty()) {
      existingOrder.getOrderItems().clear();
      for (var item : partialOrder.getOrderItems()) {
        item.setOrder(existingOrder);
        existingOrder.getOrderItems().add(item);
      }
      syncDerivedFieldsFromItems(existingOrder);
      if (existingOrder.getProductName() != null) {
        existingOrder.setProductName(helper.toTitleCase(existingOrder.getProductName()));
      }
    } else if (partialOrder.getProductName() != null) {
      existingOrder.setProductName(helper.toTitleCase(partialOrder.getProductName()));
    }

    if (partialOrder.getQuantity() != null
        && (partialOrder.getOrderItems() == null || partialOrder.getOrderItems().isEmpty())) {
      existingOrder.setQuantity(partialOrder.getQuantity());
    }

    if (partialOrder.getTotalAmount() != null
        && (partialOrder.getOrderItems() == null || partialOrder.getOrderItems().isEmpty())) {
      existingOrder.setTotalAmount(partialOrder.getTotalAmount());
    }

    if (partialOrder.getStatus() != null) {
      existingOrder.setStatus(partialOrder.getStatus());
    }

    if (partialOrder.getOrderDate() != null) {
      existingOrder.setOrderDate(partialOrder.getOrderDate());
    }

    if (partialOrder.getDeliveryDate() != null) {
      existingOrder.setDeliveryDate(partialOrder.getDeliveryDate());
    }

    if (partialOrder.getPoOrderNo() != null) {
      existingOrder.setPoOrderNo(partialOrder.getPoOrderNo());
    }

    if (partialOrder.getOrderNote() != null) {
      existingOrder.setOrderNote(partialOrder.getOrderNote());
    }

    validateOrderDates(existingOrder);

    return orderRepository.save(existingOrder);
  }

  private void resolveClientForCompany(Order order, Long companyId) {
    if (order.getClient() == null) {
      return;
    }
    order.setClient(resolveClientForCompany(order.getClient(), companyId));
  }

  private Client resolveClientForCompany(Client client, Long companyId) {
    if (client == null || client.getId() == null) {
      throw new IllegalArgumentException("Client is required.");
    }

    return clientRepository.findByIdAndCompanyId(client.getId(), companyId).orElseThrow(
        () -> new IllegalArgumentException("Selected client was not found for this company."));
  }

  /**
   * TENANT-AWARE: Get a single order by id for the authenticated company.
   */
  public Order getOrderByIdAndCompanyId(Long id, Long companyId) {
    return orderRepository.findByIdAndCompanyId(id, companyId).orElse(null);
  }


  /**
   * TENANT-AWARE: Get aggregated order statistics per client for the admin Order Statistics page.
   * Orders are grouped by client (name), counted, totalled, and ranked by order count descending.
   * The "statusFilter" parameter accepts "ACTIVE", "COMPLETED", or "ALL" (default). Aggregation and
   * filtering are pushed to the database via a JPQL GROUP BY query.
   *
   * @param companyId Company ID
   * @param startDate Start of order date range (inclusive)
   * @param endDate End of order date range (inclusive)
   * @param statusFilter "ACTIVE" | "COMPLETED" | "ALL"
   * @return Ordered list of per-client stats with percentage of total
   */
  public List<ClientOrderStatDTO> getClientOrderStats(Long companyId, LocalDate startDate,
      LocalDate endDate, String statusFilter) {
    List<OrderStatus> statuses = resolveStatuses(statusFilter);
    List<Object[]> rows =
        orderRepository.findClientOrderStats(companyId, startDate, endDate, statuses);

    if (rows.isEmpty()) {
      return List.of();
    }

    long total = rows.stream().mapToLong(r -> (Long) r[2]).sum();

    return rows.stream().map(r -> {
      Long clientId = (Long) r[0];
      String clientName = r[1] != null ? (String) r[1] : "Unknown";
      long count = (Long) r[2];
      double amount = ((Number) r[3]).doubleValue();
      double pct = Math.round((count * 10000.0 / total)) / 100.0;
      return new ClientOrderStatDTO(clientId, clientName, count, amount, pct);
    }).toList();
  }

  /**
   * TENANT-AWARE: Get orders for a specific client within a date range, with optional status
   * filter. Used for the Order Statistics drill-down table. Filtering is pushed to the database.
   *
   * @param companyId Company ID
   * @param clientId Client ID (may be null for legacy orders without client relationship)
   * @param clientName Fallback name match when clientId is null
   * @param startDate Start of order date range (inclusive)
   * @param endDate End of order date range (inclusive)
   * @param statusFilter "ACTIVE" | "COMPLETED" | "ALL"
   * @return List of matching orders sorted by order date descending
   */
  public List<Order> getOrdersByClientAndDateRange(Long companyId, Long clientId, String clientName,
      LocalDate startDate, LocalDate endDate, String statusFilter) {
    List<OrderStatus> statuses = resolveStatuses(statusFilter);
    if (clientId != null) {
      return orderRepository.findByCompanyAndDateRangeAndClientId(companyId, startDate, endDate,
          clientId, statuses);
    }
    if (clientName == null || clientName.isBlank()) {
      return List.of();
    }
    if ("Unknown".equalsIgnoreCase(clientName)) {
      return orderRepository.findByCompanyAndDateRangeAndNoClient(companyId, startDate, endDate,
          statuses);
    }
    return List.of();
  }

  /**
   * Maps a status filter string to the corresponding list of OrderStatus enum values.
   *
   * @param statusFilter "ACTIVE" | "COMPLETED" | anything else (treated as "ALL")
   * @return List of matching OrderStatus values
   */
  private List<OrderStatus> resolveStatuses(String statusFilter) {
    if ("ACTIVE".equals(statusFilter)) {
      return Arrays.stream(OrderStatus.values()).filter(s -> !s.isFinal()).toList();
    }
    if ("COMPLETED".equals(statusFilter)) {
      return Arrays.stream(OrderStatus.values()).filter(OrderStatus::isFinal).toList();
    }
    return List.of(OrderStatus.values());
  }

  /**
   * Filters the already tenant-scoped dashboard orders for urgent notices without another query.
   */
  public List<Order> getUrgentOrdersFromOrders(List<Order> orders) {
    LocalDate sevenDaysFromNow = LocalDate.now().plusDays(7);

    return orders.stream()
        .filter(order -> order.getDeliveryDate() != null
            && !order.getDeliveryDate().isAfter(sevenDaysFromNow))
        .filter(order -> !order.getStatus().isFinal()).sorted(Comparator
            .comparing(Order::getDeliveryDate, Comparator.nullsLast(Comparator.naturalOrder())))
        .toList();
  }

  /**
   * Filters dashboard projections for urgent notices, preserving cutoff, status, and sort rules.
   */
  public List<DashboardOrderDTO> getUrgentDashboardOrders(List<DashboardOrderDTO> orders) {
    LocalDate sevenDaysFromNow = LocalDate.now().plusDays(7);
    return orders.stream()
        .filter(order -> order.getDeliveryDate() != null
            && !order.getDeliveryDate().isAfter(sevenDaysFromNow))
        .filter(order -> !order.getStatus().isFinal())
        .sorted(java.util.Comparator.comparing(DashboardOrderDTO::getDeliveryDate)).toList();
  }
}
