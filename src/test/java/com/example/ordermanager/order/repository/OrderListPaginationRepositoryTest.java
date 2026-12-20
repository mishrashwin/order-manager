package com.example.ordermanager.order.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.ordermanager.company.entity.Company;
import com.example.ordermanager.company.repository.CompanyRepository;
import com.example.ordermanager.dashboard.dto.DashboardOrderItemDTO;
import com.example.ordermanager.order.entity.Order;
import com.example.ordermanager.order.entity.OrderStatus;
import jakarta.persistence.EntityManager;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;
import org.hibernate.SessionFactory;
import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.orm.jpa.HibernatePropertiesCustomizer;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

/** Verifies SQL pagination, tenant filters, stable boundaries, and the Orders list batch query. */
@DataJpaTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:order_list_pagination;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
    "spring.datasource.username=sa", "spring.datasource.password=",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.jpa.hibernate.ddl-auto=create-drop", "spring.jpa.show-sql=false",
    "spring.jpa.properties.hibernate.generate_statistics=true",
    "spring.jpa.properties.hibernate.query.fail_on_pagination_over_collection_fetch=true",
    "spring.flyway.enabled=false"})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import(OrderListPaginationRepositoryTest.SqlCaptureConfiguration.class)
class OrderListPaginationRepositoryTest {

  private static final LocalDate START = LocalDate.of(2026, 5, 1);
  private static final LocalDate MIDDLE = LocalDate.of(2026, 5, 15);
  private static final LocalDate END = LocalDate.of(2026, 5, 31);
  private static final LocalDate BEFORE_START = START.minusDays(1);
  private static final PageRequest MIDDLE_PAGE = PageRequest.of(1, 2);

  @Autowired
  private OrderRepository orderRepository;
  @Autowired
  private CompanyRepository companyRepository;
  @Autowired
  private JdbcTemplate jdbcTemplate;
  @Autowired
  private EntityManager entityManager;
  @Autowired
  private SessionFactory sessionFactory;
  @Autowired
  private SqlCapture sqlCapture;

  private Long companyAId;
  private Long companyBId;
  private final List<Long> companyAOrderIds = new ArrayList<>();
  private final List<Long> companyBOrderIds = new ArrayList<>();

  /** Creates two tenants with shared search terms, overlapping date ranges, and item rows. */
  @BeforeEach
  void createTenantFixtures() {
    companyAOrderIds.clear();
    companyBOrderIds.clear();
    Company companyA = companyRepository.saveAndFlush(new Company("Pagination Company A"));
    Company companyB = companyRepository.saveAndFlush(new Company("Pagination Company B"));
    companyAId = companyA.getId();
    companyBId = companyB.getId();

    createCompanyOrders(companyA, "A", companyAOrderIds);
    createCompanyOrders(companyB, "B", companyBOrderIds);
    sessionFactory.getStatistics().setStatisticsEnabled(true);
  }

  /** Checks all four active list queries for database paging, tenant count filters, and batching. */
  @Test
  void activeListQueriesPaginateInDatabaseAndBatchOnlyCurrentTenantPageIds() {
    assertPageAndBatch(5, () -> orderRepository.findAllByCompanyIdOrderByCreatedAt(
        companyAId, MIDDLE_PAGE));
    assertPageAndBatch(4, () -> orderRepository.searchOrdersWithoutDate(
        companyAId, "MATCH", MIDDLE_PAGE));
    assertPageAndBatch(4, () -> orderRepository.findOrdersByCompanyAndDateRange(
        companyAId, START, END, MIDDLE_PAGE));
    assertPageAndBatch(3, () -> orderRepository.searchOrdersByDate(
        companyAId, "MATCH", START, END, MIDDLE_PAGE));
    assertPageAndBatch(4, () -> orderRepository.findByCompanyIdAndOrderDateBetween(
        companyAId, START, END, MIDDLE_PAGE));

    assertPageAndBatch(5, () -> orderRepository.findAllByCompanyIdOrderByCreatedAt(
        companyBId, MIDDLE_PAGE));
    assertPageAndBatch(4, () -> orderRepository.searchOrdersWithoutDate(
        companyBId, "MATCH", MIDDLE_PAGE));
    assertPageAndBatch(4, () -> orderRepository.findOrdersByCompanyAndDateRange(
        companyBId, START, END, MIDDLE_PAGE));
    assertPageAndBatch(3, () -> orderRepository.searchOrdersByDate(
        companyBId, "MATCH", START, END, MIDDLE_PAGE));
  }

  /** Checks first, middle, last, beyond-last, exact-page, and timestamp-tie ordering boundaries. */
  @Test
  void unfilteredPagesKeepStableCreationOrderingWithoutDuplicatesOrGaps() {
    jdbcTemplate.update("update orders set created_at = ? where id = ?",
        Timestamp.from(Instant.parse("2026-06-02T00:00:00Z")), companyAOrderIds.get(0));
    jdbcTemplate.update("update orders set created_at = ? where id = ?",
        Timestamp.from(Instant.parse("2026-06-02T00:00:00Z")), companyAOrderIds.get(1));
    jdbcTemplate.update("update orders set created_at = ? where id = ?",
        Timestamp.from(Instant.parse("2026-06-03T00:00:00Z")), companyAOrderIds.get(2));
    jdbcTemplate.update("update orders set created_at = null where id = ?",
        companyAOrderIds.get(3));
    jdbcTemplate.update("update orders set created_at = ? where id = ?",
        Timestamp.from(Instant.parse("2026-06-01T00:00:00Z")), companyAOrderIds.get(4));
    jdbcTemplate.update("update orders set created_at = ? where id = ?",
        Timestamp.from(Instant.parse("2026-06-04T00:00:00Z")), companyBOrderIds.get(0));
    entityManager.clear();

    List<Long> expected = List.of(companyAOrderIds.get(2), companyAOrderIds.get(1),
        companyAOrderIds.get(0), companyAOrderIds.get(4), companyAOrderIds.get(3));
    PageRequest twoRows = PageRequest.of(0, 2);
    List<Long> first = orderIds(
        orderRepository.findAllByCompanyIdOrderByCreatedAt(companyAId, twoRows));
    List<Long> middle = orderIds(
        orderRepository.findAllByCompanyIdOrderByCreatedAt(companyAId, twoRows.next()));
    List<Long> last = orderIds(orderRepository.findAllByCompanyIdOrderByCreatedAt(
        companyAId, PageRequest.of(2, 2)));

    assertThat(first).containsExactlyElementsOf(expected.subList(0, 2));
    assertThat(middle).containsExactlyElementsOf(expected.subList(2, 4));
    assertThat(last).containsExactly(expected.get(4));
    assertThat(first).doesNotContainAnyElementsOf(middle);
    assertThat(first).doesNotContainAnyElementsOf(last);
    assertThat(middle).doesNotContainAnyElementsOf(last);
    assertThat(orderIds(orderRepository.findAllByCompanyIdOrderByCreatedAt(
        companyAId, PageRequest.of(3, 2)))).isEmpty();
    assertThat(orderRepository.findAllByCompanyIdOrderByCreatedAt(
        companyAId, PageRequest.of(0, 5))).hasSize(5);
    assertThat(orderRepository.searchOrdersWithoutDate(
        companyAId, "A-START", PageRequest.of(0, 2))).hasSize(1);
    assertThat(orderRepository.searchOrdersWithoutDate(
        companyAId, "NO-SUCH-ORDER", PageRequest.of(0, 2))).isEmpty();
    assertThat(orderRepository.findOrdersByCompanyAndDateRange(
        companyAId, END.plusDays(1), END.plusDays(5), PageRequest.of(0, 2))).isEmpty();
    assertThat(orderRepository.searchOrdersByDate(
        companyAId, "MATCH", END.plusDays(1), END.plusDays(5), PageRequest.of(0, 2))).isEmpty();
  }

  /** Confirms increasing page rows and multiple items still use one summary query. */
  @Test
  void summaryQueryCountStaysConstantForFullPageWithMultipleItems() {
    sessionFactory.getStatistics().clear();
    sqlCapture.clear();
    Page<Order> page = orderRepository.findAllByCompanyIdOrderByCreatedAt(
        companyAId, PageRequest.of(0, 5));

    List<DashboardOrderItemDTO> summaries =
        orderRepository.findDashboardItemsByOrderIds(orderIds(page));

    assertThat(summaries).hasSize(6);
    assertThat(sessionFactory.getStatistics().getPrepareStatementCount()).isEqualTo(3);
    assertThat(sqlCapture.statements().stream()
        .filter(sql -> sql.contains(" from order_items ")).count()).isEqualTo(1);
  }

  /** Asserts one page query, its count query, and one batch query with no collection fetch. */
  private void assertPageAndBatch(long expectedTotal, Supplier<Page<Order>> pageQuery) {
    sessionFactory.getStatistics().clear();
    sqlCapture.clear();

    Page<Order> page = pageQuery.get();
    assertThat(page.getTotalElements()).isEqualTo(expectedTotal);
    assertThat(page.getNumber()).isEqualTo(MIDDLE_PAGE.getPageNumber());
    assertThat(page.getSize()).isEqualTo(MIDDLE_PAGE.getPageSize());
    List<Long> pageIds = orderIds(page);
    List<DashboardOrderItemDTO> summaries = orderRepository.findDashboardItemsByOrderIds(pageIds);

    assertThat(summaries).isNotEmpty();
    assertThat(summaries).extracting(DashboardOrderItemDTO::getOrderId)
        .containsOnlyElementsOf(pageIds);
    long expectedStatementCount = expectedTotal == 3 ? 2 : 3;
    assertThat(sessionFactory.getStatistics().getPrepareStatementCount())
        .isEqualTo(expectedStatementCount);

    List<String> statements = sqlCapture.statements();
    String pageSql = statements.stream().filter(sql -> sql.contains(" from orders "))
        .filter(sql -> sql.contains("offset ")).findFirst().orElseThrow();
    assertThat(pageSql).contains("company_id").contains("fetch").doesNotContain("order_items");
    List<String> countStatements = statements.stream().filter(sql -> sql.contains("count("))
        .toList();
    if (expectedTotal == 3) {
      // Spring Data infers this partial final page's total from its offset and content size.
      assertThat(countStatements).isEmpty();
    } else {
      assertThat(countStatements).hasSize(1);
      assertThat(countStatements.get(0)).contains("orders").contains("company_id");
    }
    assertThat(statements).anySatisfy(sql -> assertThat(sql)
        .contains(" from order_items ").contains("order_id in "));
  }

  /** Creates matching and nonmatching orders that touch inclusive date boundaries per tenant. */
  private void createCompanyOrders(Company company, String prefix, List<Long> targetIds) {
    targetIds.add(createOrder(company, prefix + "-START", "MATCH " + prefix, START));
    targetIds.add(createOrder(company, prefix + "-MIDDLE", "MATCH " + prefix, MIDDLE));
    targetIds.add(createOrder(company, prefix + "-END", "MATCH " + prefix, END));
    targetIds.add(createOrder(company, prefix + "-BEFORE", "MATCH " + prefix, BEFORE_START));
    targetIds.add(createOrder(company, prefix + "-OTHER", "OTHER " + prefix, MIDDLE));

    int itemId = prefix.equals("A") ? 1000 : 2000;
    for (Long orderId : targetIds) {
      insertItem(itemId++, orderId, "Item " + prefix, 1);
    }
    insertItem(itemId, targetIds.get(0), "Second item " + prefix, 2);
  }

  /** Persists an order with tenant-owned fields and the requested searchable product name. */
  private Long createOrder(Company company, String poNumber, String productName, LocalDate date) {
    Order order = new Order();
    order.setCompany(company);
    order.setOrderDate(date);
    order.setDeliveryDate(date.plusDays(1));
    order.setStatus(OrderStatus.CREATED);
    order.setProductName(productName);
    order.setQuantity(1);
    order.setTotalAmount(10.0);
    order.setPoOrderNo(poNumber);
    return orderRepository.saveAndFlush(order).getId();
  }

  /** Inserts a minimal item row so the production DTO batch query can be measured. */
  private void insertItem(int itemId, Long orderId, String productName, int quantity) {
    jdbcTemplate.update("insert into order_items (id, order_id, product_name, quantity) "
        + "values (?, ?, ?, ?)", itemId, orderId, productName, quantity);
  }

  /** Returns order IDs in the repository page's displayed order. */
  private List<Long> orderIds(Page<Order> page) {
    return page.getContent().stream().map(Order::getId).toList();
  }

  /** Captures Hibernate SQL without changing production logging or query behavior. */
  static class SqlCapture implements StatementInspector {
    private final List<String> statements = new CopyOnWriteArrayList<>();

    /** Records a normalized SQL statement and returns it unchanged to Hibernate. */
    @Override
    public String inspect(String sql) {
      statements.add(sql.toLowerCase(Locale.ROOT).replaceAll("\\s+", " "));
      return sql;
    }

    /** Clears prior statements before an isolated query-count assertion. */
    void clear() {
      statements.clear();
    }

    /** Returns a snapshot of the SQL statements captured for the current assertion. */
    List<String> statements() {
      return List.copyOf(statements);
    }
  }

  /** Registers SQL capture only inside this repository test context. */
  @TestConfiguration
  static class SqlCaptureConfiguration {
    /** Supplies the test SQL collector to Hibernate's per-test SessionFactory. */
    @Bean
    SqlCapture sqlCapture() {
      return new SqlCapture();
    }

    /** Installs the test-only statement inspector without changing application properties. */
    @Bean
    HibernatePropertiesCustomizer sqlCaptureCustomizer(SqlCapture capture) {
      return properties -> properties.put("hibernate.session_factory.statement_inspector", capture);
    }
  }
}
