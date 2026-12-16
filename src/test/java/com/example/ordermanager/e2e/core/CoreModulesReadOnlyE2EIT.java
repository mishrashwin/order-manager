package com.example.ordermanager.e2e.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.ordermanager.OrderManagerApplication;
import com.example.ordermanager.e2e.E2EDatabaseGuard;
import com.example.ordermanager.e2e.E2ENetworkIsolationConfiguration;
import com.example.ordermanager.e2e.PlaywrightTestBase;
import com.example.ordermanager.e2e.pages.LoginPage;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.options.AriaRole;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;

/** Covers tenant-scoped core module browsing in Chromium without submitting write forms. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    classes = OrderManagerApplication.class)
@ActiveProfiles("e2e")
@ContextConfiguration(initializers = E2EDatabaseGuard.class)
@Import(E2ENetworkIsolationConfiguration.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CoreModulesReadOnlyE2EIT extends PlaywrightTestBase {

  private static final int PAGE_SIZE = 10;
  private static final String TEST_PASSWORD = "e2e-only-password";

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @Autowired
  private PasswordEncoder passwordEncoder;

  private TenantFixture userTenant;
  private TenantFixture adminTenant;
  private TenantFixture emptyTenant;

  /** Seeds two populated tenants and one empty tenant once for independent browser scenarios. */
  @BeforeAll
  void createReadOnlyFixtures() {
    String unique = UUID.randomUUID().toString().replace("-", "").substring(0, 12)
        .toUpperCase(java.util.Locale.ROOT);
    userTenant = createTenant("USER", "USER", unique);
    adminTenant = createTenant("ADMIN", "ADMIN", unique);
    emptyTenant = createEmptyTenant(unique);
  }

  /** Checks USER navigation, tenant data, search, pagination, and direct foreign-order denial. */
  @Test
  void userTenant_readsOnlyOwnCoreModuleData() {
    login(userTenant);
    assertDashboardForTenant(userTenant, adminTenant);

    assertModuleList(userTenant, adminTenant, "Orders", "/orders", "table.unified-table",
        "nav[aria-label='Order pagination']");
    assertModuleList(userTenant, adminTenant, "Clients", "/clients", "#clientTable",
        "nav[aria-label='Client pagination']");
    assertModuleList(userTenant, adminTenant, "Products", "/products", "table.unified-table",
        "nav[aria-label='Product pagination']");
    assertModuleList(userTenant, adminTenant, "Vendors", "/vendors", "#vendor-list table",
        "nav[aria-label='Vendor pagination']");

    page.navigate(baseUrl + "/vendors/bulk-upload/management");
    assertTrue(page.url().contains("/access-denied?reason=forbidden"));
    page.navigate(baseUrl + "/orders/edit/" + adminTenant.orderIds.get(0));
    assertTrue(page.url().endsWith("/orders"));
    assertFalse(page.locator("body").innerText().contains(adminTenant.orderSearchValue));
  }

  /** Checks ADMIN access and confirms its lists remain limited to its own tenant's records. */
  @Test
  void adminTenant_readsOnlyOwnCoreModuleData() {
    login(adminTenant);
    assertDashboardForTenant(adminTenant, userTenant);

    assertModuleList(adminTenant, userTenant, "Orders", "/orders", "table.unified-table",
        "nav[aria-label='Order pagination']");
    assertModuleList(adminTenant, userTenant, "Clients", "/clients", "#clientTable",
        "nav[aria-label='Client pagination']");
    assertModuleList(adminTenant, userTenant, "Products", "/products", "table.unified-table",
        "nav[aria-label='Product pagination']");
    assertModuleList(adminTenant, userTenant, "Vendors", "/vendors", "#vendor-list table",
        "nav[aria-label='Vendor pagination']");

    page.navigate(baseUrl + "/vendors/bulk-upload/management");
    assertTrue(page.url().endsWith("/vendors/bulk-upload/management"));
    assertTrue(page.locator("body").innerText().contains("Vendor"));
  }

  /** Verifies empty list messages and the empty dashboard for a tenant with no module records. */
  @Test
  void emptyTenant_seesModuleEmptyStates() {
    login(emptyTenant);
    page.navigate(baseUrl + "/dashboard");
    assertEquals(0, page.locator(".order-card").count());

    page.navigate(baseUrl + "/orders");
    assertTrue(page.getByText("No orders found",
        new com.microsoft.playwright.Page.GetByTextOptions().setExact(true)).isVisible());
    page.navigate(baseUrl + "/clients");
    assertTrue(page.getByText("No clients found",
        new com.microsoft.playwright.Page.GetByTextOptions().setExact(true)).isVisible());
    page.navigate(baseUrl + "/products");
    assertTrue(page.getByText("No products found",
        new com.microsoft.playwright.Page.GetByTextOptions().setExact(true)).isVisible());
    page.navigate(baseUrl + "/vendors");
    assertTrue(page.getByText("No vendors found",
        new com.microsoft.playwright.Page.GetByTextOptions().setExact(true)).isVisible());
  }

  /** Covers order date filtering and confirms the dashboard's date range excludes older rows. */
  @Test
  void orderDateFilters_showOnlyRowsInsideTenantDateRange() {
    login(userTenant);
    String oldDate = userTenant.historicOrderDate.toString();
    page.navigate(baseUrl + "/orders?startDate=" + oldDate + "&endDate=" + oldDate);
    assertEquals(1, page.locator("table.unified-table tbody tr").count());
    assertTrue(page.locator("table.unified-table tbody tr").innerText()
        .contains(userTenant.historicOrderSearchValue));
    assertFalse(page.locator("body").innerText().contains(adminTenant.orderSearchValue));

    page.navigate(baseUrl + "/dashboard?startDate=" + oldDate + "&endDate=" + oldDate);
    assertEquals(1, page.locator(".order-card").count());
    assertEquals(userTenant.historicOrderSearchValue,
        page.locator(".order-card").getAttribute("data-po-order-no"));
  }

  /** Logs in through the actual CSRF-protected form for one synthetic tenant account. */
  private void login(TenantFixture tenant) {
    LoginPage loginPage = new LoginPage(page);
    loginPage.open(baseUrl);
    loginPage.login(tenant.username, TEST_PASSWORD);
    page.waitForURL(baseUrl + "/dashboard");
  }

  /** Checks module navigation, tenant visibility, server search, and page boundaries. */
  private void assertModuleList(TenantFixture tenant, TenantFixture otherTenant, String navLabel,
      String path, String tableSelector, String paginationSelector) {
    page.navigate(baseUrl + "/dashboard");
    page.getByRole(AriaRole.LINK,
        new com.microsoft.playwright.Page.GetByRoleOptions().setName(navLabel)).click();
    assertTrue(page.url().endsWith(path));

    Locator table = page.locator(tableSelector);
    assertEquals(PAGE_SIZE, table.locator("tbody tr").count());
    assertTrue(table.innerText().contains(tenant.moduleMarkerPrefix(navLabel)));
    assertFalse(table.innerText().contains(otherTenant.moduleMarkerPrefix(navLabel)));
    if ("Orders".equals(navLabel)) {
      assertTrue(table.innerText().contains(tenant.moduleMarkerPrefix("Clients")));
      assertFalse(table.innerText().contains(otherTenant.moduleMarkerPrefix("Clients")));
      String tableMarkup = table.evaluate("table => table.outerHTML").toString();
      assertTrue(tableMarkup.contains(">Product<"));
      assertTrue(tableMarkup.contains("Order Value"));
      assertTrue(tableMarkup.contains(">Status<"));
      assertTrue(tableMarkup.contains("Order Date"));
      assertTrue(tableMarkup.contains("Delivery Date"));
      assertTrue(table.locator("tbody").innerText().contains("[2]"), table.locator("tbody").innerText());
      for (int itemIndex = 1; itemIndex <= 4; itemIndex++) {
        assertTrue(table.locator("tbody").innerText().contains("ITEM " + itemIndex + " [2]"));
      }
      assertTrue(table.locator("tbody").innerText().contains(tenant.products.get(4) + " [1]"));
      assertTrue(table.locator("tbody").innerText().contains("100.00"));
      assertTrue(tableMarkup.contains("</tbody>"));
      assertTrue(page.locator("body").innerText().contains("Total Orders:"));
    }
    if ("Products".equals(navLabel)) {
      assertTrue(table.innerText().contains(tenant.moduleMarkerPrefix("Vendors")));
      assertFalse(table.innerText().contains(otherTenant.moduleMarkerPrefix("Vendors")));
    }
    String deleteTitle = switch (navLabel) {
      case "Orders" -> "Delete order";
      case "Clients" -> "Delete client";
      case "Products" -> "Delete product";
      case "Vendors" -> "Delete vendor";
      default -> throw new IllegalArgumentException("Unsupported module: " + navLabel);
    };
    if ("USER".equals(tenant.role)) {
      assertEquals(0, page.locator("button[title='" + deleteTitle + "']").count());
    } else {
      assertTrue(page.locator("button[title='" + deleteTitle + "']").count() > 0);
    }

    page.locator(paginationSelector)
        .getByRole(AriaRole.LINK, new Locator.GetByRoleOptions().setName("Next")).click();
    assertTrue(page.url().contains("page=1"));
    assertEquals(1, page.locator(tableSelector + " tbody tr").count());
    assertTrue(
        page.locator(tableSelector).innerText().contains(tenant.moduleMarkerPrefix(navLabel)));
    assertFalse(
        page.locator(tableSelector).innerText().contains(otherTenant.moduleMarkerPrefix(navLabel)));

    page.navigate(baseUrl + path);
    Locator searchInput = page.locator("form[method='get'][action='" + path
        + "'] input[type='text'][name='search']");
    assertTrue(searchInput.isVisible());
    searchInput.fill(tenant.searchValue(navLabel));
    page.getByRole(AriaRole.BUTTON,
        new com.microsoft.playwright.Page.GetByRoleOptions().setName("Search")).click();
    assertEquals(1, page.locator(tableSelector + " tbody tr").count());
    assertTrue(page.locator(tableSelector).innerText().contains(tenant.searchValue(navLabel)));
    assertFalse(
        page.locator(tableSelector).innerText().contains(otherTenant.searchValue(navLabel)));
  }

  /** Verifies dashboard rows are tenant-scoped and the in-page search filters visible cards. */
  private void assertDashboardForTenant(TenantFixture tenant, TenantFixture otherTenant) {
    page.navigate(baseUrl + "/dashboard");
    assertEquals(PAGE_SIZE + 1, page.locator(".order-card").count());
    assertTrue(page.locator(".board").innerText().contains(tenant.orderSearchValue));
    assertFalse(page.locator(".board").innerText().contains(otherTenant.orderSearchValue));

    page.locator("#dashboardSearchInput").fill(tenant.orderSearchValue);
    page.waitForFunction(
        "(po) => Array.from(document.querySelectorAll('.order-card'))"
            + ".filter(card => getComputedStyle(card).display !== 'none').length === 1 && "
            + "Array.from(document.querySelectorAll('.order-card')).some(card => "
            + "card.dataset.poOrderNo === po && getComputedStyle(card).display !== 'none')",
        tenant.orderSearchValue);
    assertTrue(page.locator(".order-card:visible").first().getAttribute("data-po-order-no")
        .equals(tenant.orderSearchValue));
  }

  /** Creates a populated tenant and inserts unique list, search, and historical-order fixtures. */
  private TenantFixture createTenant(String marker, String role, String unique) {
    Long companyId = createCompany(marker, unique);
    String username = "phase2-" + marker.toLowerCase(java.util.Locale.ROOT) + "-" + unique;
    createUser(companyId, username, role, marker, unique);

    List<String> clients = new ArrayList<>();
    List<String> products = new ArrayList<>();
    List<String> vendors = new ArrayList<>();
    List<Long> orderIds = new ArrayList<>();
    List<String> orderSearchValues = new ArrayList<>();
    Long vendorId = jdbcTemplate.queryForObject(
        "INSERT INTO vendors (company_name, company_id) VALUES (?, ?) RETURNING id", Long.class,
        moduleName(marker, unique, "VENDOR", 1), companyId);
    Long firstClientId = null;

    for (int index = 1; index <= PAGE_SIZE + 1; index++) {
      String client = moduleName(marker, unique, "CLIENT", index);
      String product = moduleName(marker, unique, "PRODUCT", index);
      String vendor = moduleName(marker, unique, "VENDOR", index);
      Long clientId = jdbcTemplate.queryForObject(
          "INSERT INTO clients (name, company_id) VALUES (?, ?) RETURNING id", Long.class, client,
          companyId);
      if (index == 1) {
        firstClientId = clientId;
      }
      if (index > 1) {
        jdbcTemplate.update("INSERT INTO vendors (company_name, company_id) VALUES (?, ?)", vendor,
            companyId);
      }
      jdbcTemplate.update("INSERT INTO products (name, vendor_id, company_id) VALUES (?, ?, ?)",
          product, vendorId, companyId);
      String poOrderNo = "PH2-" + marker + "-" + unique + "-ORDER-" + String.format("%02d", index);
      Long orderId = insertOrder(companyId, clientId, product, poOrderNo, LocalDate.now());
      clients.add(client);
      products.add(product);
      vendors.add(vendor);
      orderIds.add(orderId);
      orderSearchValues.add(poOrderNo);
      if (index <= 4) {
        jdbcTemplate.update("INSERT INTO order_items (order_id, product_name, quantity, unit_price) "
            + "VALUES (?, ?, 2, 50.00)", orderId, "ITEM " + index);
      }
    }

    LocalDate historicOrderDate = LocalDate.now().minusDays(90);
    String historicPo = "PH2-" + marker + "-" + unique + "-HISTORIC";
    insertOrder(companyId, firstClientId, "Historical " + marker, historicPo, historicOrderDate);
    return new TenantFixture(marker, role, username, clients, products, vendors, orderIds,
        orderSearchValues.get(0), historicOrderDate, historicPo);
  }

  /** Creates an approved tenant and enabled account without adding module records. */
  private TenantFixture createEmptyTenant(String unique) {
    Long companyId = createCompany("EMPTY", unique);
    String username = "phase2-empty-" + unique;
    createUser(companyId, username, "USER", "EMPTY", unique);
    return new TenantFixture("EMPTY", "USER", username, List.of(), List.of(), List.of(), List.of(),
        "", LocalDate.now().minusDays(90), "");
  }

  /** Inserts an approved active Company used only by this E2E test class. */
  private Long createCompany(String marker, String unique) {
    return jdbcTemplate.queryForObject(
        "INSERT INTO companies (name, active, approval_status) VALUES (?, TRUE, 'APPROVED') "
            + "RETURNING id",
        Long.class, "E2E PHASE2 " + marker + " " + unique);
  }

  /** Inserts a login-enabled synthetic account with a unique email and mobile value. */
  private void createUser(Long companyId, String username, String role, String marker,
      String unique) {
    jdbcTemplate.update(
        "INSERT INTO users (first_name, last_name, username, email, mobile_number, password, "
            + "role, enabled, account_active, company_id) VALUES (?, ?, ?, ?, ?, ?, ?, TRUE, TRUE, ?)",
        "E2E", marker, username, username + "@example.invalid",
        "9" + unique.substring(0, 8) + marker.charAt(0), passwordEncoder.encode(TEST_PASSWORD),
        role, companyId);
  }

  /** Inserts one synthetic order with a tenant-owned Client and date for list/dashboard filters. */
  private Long insertOrder(Long companyId, Long clientId, String productName, String poOrderNo,
      LocalDate orderDate) {
    return jdbcTemplate.queryForObject(
        "INSERT INTO orders (client_id, product_name, quantity, total_amount, po_order_no, "
            + "status, order_date, delivery_date, company_id) "
            + "VALUES (?, ?, 1, 100.00, ?, 'CREATED', ?, ?, ?) RETURNING id",
        Long.class, clientId, productName, poOrderNo, orderDate, orderDate.plusDays(10), companyId);
  }

  /** Produces a unique readable marker for a module list row. */
  private String moduleName(String marker, String unique, String module, int index) {
    return "PH2-" + marker + "-" + module + "-" + unique + "-" + String.format("%02d", index);
  }

  /**
   * Holds one tenant's synthetic data and selects module-specific markers for browser assertions.
   */
  private static final class TenantFixture {
    private final String marker;
    private final String role;
    private final String username;
    private final List<String> clients;
    private final List<String> products;
    private final List<String> vendors;
    private final List<Long> orderIds;
    private final String orderSearchValue;
    private final LocalDate historicOrderDate;
    private final String historicOrderSearchValue;

    /** Stores fixture values shared by isolated tenant browser scenarios. */
    private TenantFixture(String marker, String role, String username, List<String> clients,
        List<String> products, List<String> vendors, List<Long> orderIds, String orderSearchValue,
        LocalDate historicOrderDate, String historicOrderSearchValue) {
      this.marker = marker;
      this.role = role;
      this.username = username;
      this.clients = clients;
      this.products = products;
      this.vendors = vendors;
      this.orderIds = orderIds;
      this.orderSearchValue = orderSearchValue;
      this.historicOrderDate = historicOrderDate;
      this.historicOrderSearchValue = historicOrderSearchValue;
    }

    /** Returns a stable prefix shared by tenant rows without depending on database sort order. */
    private String moduleMarkerPrefix(String module) {
      String marker = switch (module) {
        case "Clients" -> clients.get(0);
        case "Products" -> products.get(0);
        case "Vendors" -> vendors.get(0);
        case "Orders" -> orderSearchValue;
        default -> throw new IllegalArgumentException("Unsupported module: " + module);
      };
      return marker.substring(0, marker.lastIndexOf('-'));
    }

    /** Returns the unique searchable value for one row in the selected module. */
    private String searchValue(String module) {
      return switch (module) {
        case "Clients" -> clients.get(10);
        case "Products" -> products.get(10);
        case "Vendors" -> vendors.get(10);
        case "Orders" -> orderSearchValue;
        default -> throw new IllegalArgumentException("Unsupported module: " + module);
      };
    }
  }
}
