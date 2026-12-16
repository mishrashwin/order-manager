package com.example.ordermanager.order.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.ordermanager.client.entity.Client;
import com.example.ordermanager.company.entity.Company;
import com.example.ordermanager.dashboard.dto.DashboardOrderDTO;
import com.example.ordermanager.dashboard.dto.DashboardOrderItemDTO;
import com.example.ordermanager.order.entity.Order;
import com.example.ordermanager.order.entity.OrderStatus;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

/** Runs dashboard JPQL projections against Hibernate and an H2 PostgreSQL-mode database. */
@DataJpaTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:dashboard_projection;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
    "spring.datasource.username=sa", "spring.datasource.password=",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.jpa.hibernate.ddl-auto=create-drop", "spring.jpa.show-sql=true",
    "spring.flyway.enabled=false"})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class DashboardOrderProjectionRepositoryTest {

  @Autowired
  private OrderRepository orderRepository;
  @Autowired
  private com.example.ordermanager.company.repository.CompanyRepository companyRepository;
  @Autowired
  private com.example.ordermanager.client.repository.ClientRepository clientRepository;
  @Autowired
  private JdbcTemplate jdbcTemplate;

  /** Confirms projection selection, inclusive boundaries, tenant filter, and narrow batch rows. */
  @Test
  void dashboardProjections_selectScalarsAndOnlyReturnedTenantOrderItems() {
    Company company = companyRepository.save(new Company("Projection tenant"));
    Company otherCompany = companyRepository.save(new Company("Other tenant"));
    Client client = new Client("Dashboard client", null, null, null, null);
    client.setCompany(company);
    client = clientRepository.save(client);
    LocalDate start = LocalDate.of(2026, 5, 1);
    LocalDate end = LocalDate.of(2026, 5, 31);
    Order included = order(company, client, start);
    Order excludedTenant = order(otherCompany, null, start);
    Order excludedDate = order(company, client, end.plusDays(1));
    Order savedIncluded = orderRepository.save(included);
    orderRepository.save(excludedTenant);
    orderRepository.save(excludedDate);
    orderRepository.save(order(company, client, end));
    orderRepository.saveAndFlush(savedIncluded);
    insertItem(200L, savedIncluded.getId(), "Inserted first", 9);
    insertItem(100L, savedIncluded.getId(), "Lower item ID", 4);

    List<DashboardOrderDTO> projected = orderRepository
        .findDashboardOrdersByCompanyIdAndOrderDateBetween(company.getId(), start, end);
    List<DashboardOrderItemDTO> itemRows = orderRepository
        .findDashboardItemsByOrderIds(projected.stream().map(DashboardOrderDTO::getId).toList());

    assertThat(projected).hasSize(2);
    assertThat(projected.get(0).getCustomerName()).isEqualTo("Dashboard client");
    assertThat(projected.get(0).getStatus()).isEqualTo(OrderStatus.CREATED);
    assertThat(itemRows).hasSize(2);
    // ID 100 was inserted second and ID 200 first; the query must return ID 100's row first.
    assertThat(itemRows).extracting(DashboardOrderItemDTO::getProductName)
        .containsExactly("Lower item ID", "Inserted first");
    assertThat(itemRows).extracting(DashboardOrderItemDTO::getQuantity).containsExactly(4, 9);
    DashboardOrderDTO itemOrder =
        projected.stream().filter(orderRow -> orderRow.getId().equals(savedIncluded.getId()))
            .findFirst().orElseThrow();
    itemOrder.setItems(itemRows);
    assertThat(itemOrder.getDisplayProductSummary())
        .isEqualTo("Lower item ID [4], Inserted first [9]");
  }

  /** Confirms dashboard creation ordering and stable handling of known and legacy timestamps. */
  @Test
  void dashboardProjection_ordersByCreationTimeThenIdWithNullsLast() {
    Company company = companyRepository.save(new Company("Ordering tenant"));
    LocalDate date = LocalDate.of(2026, 6, 1);
    Order older = order(company, null, date);
    older.setCreatedAt(OffsetDateTime.parse("2026-06-02T00:00:00Z"));
    Order newer = order(company, null, date);
    newer.setCreatedAt(OffsetDateTime.parse("2026-06-03T00:00:00Z"));
    Order legacy = order(company, null, date);
    orderRepository.save(older);
    orderRepository.save(newer);
    orderRepository.save(legacy);
    jdbcTemplate.update("update orders set created_at = ? where id = ?",
        java.sql.Timestamp.from(java.time.Instant.parse("2026-06-02T00:00:00Z")), older.getId());
    jdbcTemplate.update("update orders set created_at = ? where id = ?",
        java.sql.Timestamp.from(java.time.Instant.parse("2026-06-03T00:00:00Z")), newer.getId());
    jdbcTemplate.update("update orders set created_at = null where id = ?", legacy.getId());
    assertThat(orderRepository.findById(older.getId()).orElseThrow().getCreatedAt()).isNotNull();
    assertThat(orderRepository.findById(newer.getId()).orElseThrow().getCreatedAt()).isNotNull();

    List<DashboardOrderDTO> rows = orderRepository
        .findDashboardOrdersByCompanyIdAndOrderDateBetween(company.getId(), date, date);

    assertThat(rows).extracting(DashboardOrderDTO::getId).containsExactly(newer.getId(),
        older.getId(), legacy.getId());
  }

  /** Verifies the persistence lifecycle initializes createdAt once and preserves it on update. */
  @Test
  void orderLifecycle_setsCreatedAtOnce() {
    Company company = companyRepository.save(new Company("Timestamp tenant"));
    Order order = order(company, null, LocalDate.of(2026, 6, 1));
    Order saved = orderRepository.saveAndFlush(order);
    OffsetDateTime createdAt = saved.getCreatedAt();

    assertThat(createdAt).isNotNull();
    saved.setStatus(OrderStatus.DISPATCHED);
    Order updated = orderRepository.saveAndFlush(saved);

    assertThat(updated.getCreatedAt()).isEqualTo(createdAt);
  }

  /** Inserts item rows in an ID order different from their generated insert order. */
  private void insertItem(Long itemId, Long orderId, String productName, Integer quantity) {
    jdbcTemplate.update(
        "insert into order_items (id, order_id, product_name, quantity) " + "values (?, ?, ?, ?)",
        itemId, orderId, productName, quantity);
  }

  /** Creates a tenant-owned order fixture for projection boundary assertions. */
  private Order order(Company company, Client client, LocalDate orderDate) {
    Order order = new Order();
    order.setCompany(company);
    order.setClient(client);
    order.setOrderDate(orderDate);
    order.setStatus(OrderStatus.CREATED);
    order.setProductName("Legacy product");
    order.setQuantity(1);
    order.setTotalAmount(12.0);
    order.setPoOrderNo("PO-1");
    order.setDeliveryDate(orderDate.plusDays(4));
    order.setOrderNote("Note");
    return order;
  }
}
