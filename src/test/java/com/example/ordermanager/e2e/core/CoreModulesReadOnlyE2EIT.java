package com.example.ordermanager.e2e.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertAll;

import com.example.ordermanager.OrderManagerApplication;
import com.example.ordermanager.e2e.E2EDatabaseGuard;
import com.example.ordermanager.e2e.E2ENetworkIsolationConfiguration;
import com.example.ordermanager.e2e.PlaywrightTestBase;
import com.example.ordermanager.e2e.pages.LoginPage;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.options.AriaRole;
import java.time.LocalDate;
import java.time.OffsetDateTime;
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
    assertEquals("/orders", page.evaluate("() => window.location.pathname"));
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

  /** Reproduces and guards Dashboard filter persistence across module navigation and refresh. */
  @Test
  void dashboardCustomRange_survivesClientsVendorsRefreshAndIndependentOrdersFilters() {
    login(userTenant);
    String customDate = userTenant.historicOrderDate.toString();

    page.locator("#startDate").fill(customDate);
    page.locator("#endDate").fill(customDate);
    page.getByTitle("Apply Date Filter").click();
    page.waitForFunction(
        "date => new URL(window.location.href).searchParams.get('startDate') === date "
            + "&& new URL(window.location.href).searchParams.get('endDate') === date",
        customDate);
    page.waitForFunction("() => sessionStorage.getItem('orders-dashboard-filters') !== null");
    String customDashboardUrl = page.url();
    String dashboardStorageAfterApply =
        (String) page.evaluate("sessionStorage.getItem('orders-dashboard-filters')");
    boolean dashboardPersistenceScriptIncluded =
        (Boolean) page.evaluate("Array.from(document.scripts).some(script => "
            + "script.textContent.includes('orders-dashboard-filters'))");
    int customDashboardOrderCount = page.locator(".order-card").count();
    String customDashboardStart = page.locator("#startDate").inputValue();
    String customDashboardEnd = page.locator("#endDate").inputValue();

    page.getByRole(AriaRole.LINK,
        new com.microsoft.playwright.Page.GetByRoleOptions().setName("Clients")).click();
    String clientsUrl = page.url();
    String dashboardStorageOnClients =
        (String) page.evaluate("sessionStorage.getItem('orders-dashboard-filters')");
    page.getByRole(AriaRole.LINK,
        new com.microsoft.playwright.Page.GetByRoleOptions().setName("Dashboard")).click();
    String dashboardAfterClientsUrl = page.url();
    String dashboardAfterClientsStart = page.locator("#startDate").inputValue();
    String dashboardAfterClientsEnd = page.locator("#endDate").inputValue();
    boolean historicOrderAfterClients =
        page.locator(".order-card").count() == 1 && userTenant.historicOrderSearchValue
            .equals(page.locator(".order-card").first().getAttribute("data-po-order-no"));

    page.getByRole(AriaRole.LINK,
        new com.microsoft.playwright.Page.GetByRoleOptions().setName("Vendors")).click();
    String vendorsUrl = page.url();
    String dashboardStorageOnVendors =
        (String) page.evaluate("sessionStorage.getItem('orders-dashboard-filters')");
    page.getByRole(AriaRole.LINK,
        new com.microsoft.playwright.Page.GetByRoleOptions().setName("Dashboard")).click();
    String dashboardAfterVendorsUrl = page.url();
    String dashboardAfterVendorsStart = page.locator("#startDate").inputValue();
    String dashboardAfterVendorsEnd = page.locator("#endDate").inputValue();
    boolean historicOrderAfterVendors =
        page.locator(".order-card").count() == 1 && userTenant.historicOrderSearchValue
            .equals(page.locator(".order-card").first().getAttribute("data-po-order-no"));

    page.reload();
    String dashboardAfterRefreshUrl = page.url();
    String dashboardStorageAfterRefresh =
        (String) page.evaluate("sessionStorage.getItem('orders-dashboard-filters')");
    String dashboardAfterRefreshStart = page.locator("#startDate").inputValue();
    String dashboardAfterRefreshEnd = page.locator("#endDate").inputValue();
    boolean historicOrderAfterRefresh =
        page.locator(".order-card").count() == 1 && userTenant.historicOrderSearchValue
            .equals(page.locator(".order-card").first().getAttribute("data-po-order-no"));

    page.getByRole(AriaRole.LINK,
        new com.microsoft.playwright.Page.GetByRoleOptions().setName("Orders")).click();
    LocalDate today = LocalDate.now();
    page.locator("#startDate").fill(today.toString());
    page.locator("#endDate").fill(today.toString());
    page.getByTitle("Apply Date Filter").click();
    page.locator(".om-list-toolbar form.d-flex input[name='search']")
        .fill(userTenant.orderSearchValue);
    page.getByRole(AriaRole.BUTTON,
        new com.microsoft.playwright.Page.GetByRoleOptions().setName("Search")).click();
    String ordersUrl = page.url();
    String ordersStorage = (String) page.evaluate("sessionStorage.getItem('orders-list-filters')");
    boolean ordersFilterVisible = today.toString().equals(page.locator("#startDate").inputValue())
        && today.toString().equals(page.locator("#endDate").inputValue())
        && userTenant.orderSearchValue
            .equals(page.locator(".om-list-toolbar form.d-flex input[name='search']").inputValue());

    page.getByRole(AriaRole.LINK,
        new com.microsoft.playwright.Page.GetByRoleOptions().setName("Dashboard")).click();
    String dashboardAfterOrdersUrl = page.url();
    String dashboardAfterOrdersStart = page.locator("#startDate").inputValue();
    String dashboardAfterOrdersEnd = page.locator("#endDate").inputValue();
    boolean historicOrderAfterOrders =
        page.locator(".order-card").count() == 1 && userTenant.historicOrderSearchValue
            .equals(page.locator(".order-card").first().getAttribute("data-po-order-no"));

    page.getByRole(AriaRole.LINK,
        new com.microsoft.playwright.Page.GetByRoleOptions().setName("Orders")).click();
    String ordersAfterDashboardUrl = page.url();
    boolean ordersFilterAfterDashboard =
        today.toString().equals(page.locator("#startDate").inputValue())
            && today.toString().equals(page.locator("#endDate").inputValue())
            && userTenant.orderSearchValue.equals(
                page.locator(".om-list-toolbar form.d-flex input[name='search']").inputValue());
    page.getByRole(AriaRole.LINK,
        new com.microsoft.playwright.Page.GetByRoleOptions().setName("Dashboard")).click();
    String dashboardAfterOrdersReturnUrl = page.url();
    String dashboardStorageAfterOrdersReturn =
        (String) page.evaluate("sessionStorage.getItem('orders-dashboard-filters')");
    String dashboardAfterOrdersReturnStart = page.locator("#startDate").inputValue();
    String dashboardAfterOrdersReturnEnd = page.locator("#endDate").inputValue();

    page.getByTitle("Reset Date Range").click();
    String dashboardAfterResetUrl = page.url();
    String dashboardStorageAfterReset =
        (String) page.evaluate("sessionStorage.getItem('orders-dashboard-filters')");
    String defaultStart = LocalDate.now().minusMonths(1).toString();
    String defaultEnd = today.toString();

    assertAll("Dashboard and Orders filter persistence",
        () -> assertTrue(
            customDashboardUrl.contains("startDate=" + customDate)
                && customDashboardUrl.contains("endDate=" + customDate),
            "custom dashboard URL: " + customDashboardUrl),
        () -> assertTrue(
            dashboardStorageAfterApply != null
                && dashboardStorageAfterApply.contains("startDate=" + customDate),
            "dashboard storage after apply: " + dashboardStorageAfterApply),
        () -> assertTrue(dashboardPersistenceScriptIncluded,
            "the navbar persistence script must be present in the rendered fragment"),
        () -> assertEquals(1, customDashboardOrderCount),
        () -> assertEquals(customDate, customDashboardStart),
        () -> assertEquals(customDate, customDashboardEnd),
        () -> assertTrue(clientsUrl.endsWith("/clients"), "Clients URL: " + clientsUrl),
        () -> assertTrue(
            dashboardStorageOnClients != null
                && dashboardStorageOnClients.contains("startDate=" + customDate),
            "dashboard storage on Clients: " + dashboardStorageOnClients),
        () -> assertTrue(dashboardAfterClientsUrl.contains("startDate=" + customDate),
            "Dashboard URL after Clients: " + dashboardAfterClientsUrl),
        () -> assertEquals(customDate, dashboardAfterClientsStart),
        () -> assertEquals(customDate, dashboardAfterClientsEnd),
        () -> assertTrue(historicOrderAfterClients),
        () -> assertTrue(vendorsUrl.endsWith("/vendors"), "Vendors URL: " + vendorsUrl),
        () -> assertTrue(
            dashboardStorageOnVendors != null
                && dashboardStorageOnVendors.contains("startDate=" + customDate),
            "dashboard storage on Vendors: " + dashboardStorageOnVendors),
        () -> assertTrue(dashboardAfterVendorsUrl.contains("startDate=" + customDate),
            "Dashboard URL after Vendors: " + dashboardAfterVendorsUrl),
        () -> assertEquals(customDate, dashboardAfterVendorsStart),
        () -> assertEquals(customDate, dashboardAfterVendorsEnd),
        () -> assertTrue(historicOrderAfterVendors),
        () -> assertTrue(dashboardAfterRefreshUrl.contains("startDate=" + customDate),
            "Dashboard URL after refresh: " + dashboardAfterRefreshUrl),
        () -> assertTrue(
            dashboardStorageAfterRefresh != null
                && dashboardStorageAfterRefresh.contains("startDate=" + customDate),
            "dashboard storage after refresh: " + dashboardStorageAfterRefresh),
        () -> assertEquals(customDate, dashboardAfterRefreshStart),
        () -> assertEquals(customDate, dashboardAfterRefreshEnd),
        () -> assertTrue(historicOrderAfterRefresh),
        () -> assertTrue(ordersUrl.contains("search=" + userTenant.orderSearchValue)
            && ordersUrl.contains("startDate=" + today), "Orders URL: " + ordersUrl),
        () -> assertTrue(ordersStorage != null && ordersStorage.contains("search="),
            "Orders storage: " + ordersStorage),
        () -> assertTrue(
            ordersStorage != null && !ordersStorage.contains("startDate=" + customDate),
            "Orders state must not contain Dashboard's custom range: " + ordersStorage),
        () -> assertTrue(ordersFilterVisible),
        () -> assertTrue(dashboardAfterOrdersUrl.contains("startDate=" + customDate),
            "Dashboard URL after Orders: " + dashboardAfterOrdersUrl),
        () -> assertEquals(customDate, dashboardAfterOrdersStart),
        () -> assertEquals(customDate, dashboardAfterOrdersEnd),
        () -> assertTrue(historicOrderAfterOrders),
        () -> assertTrue(
            ordersAfterDashboardUrl.contains("startDate=" + today)
                && ordersAfterDashboardUrl.contains("search=" + userTenant.orderSearchValue),
            "Orders URL after Dashboard navigation: " + ordersAfterDashboardUrl),
        () -> assertTrue(ordersFilterAfterDashboard),
        () -> assertTrue(dashboardAfterOrdersReturnUrl.contains("startDate=" + customDate),
            "Dashboard URL after returning from Orders: " + dashboardAfterOrdersReturnUrl),
        () -> assertTrue(
            dashboardStorageAfterOrdersReturn != null
                && dashboardStorageAfterOrdersReturn.contains("startDate=" + customDate),
            "Dashboard storage after returning from Orders: " + dashboardStorageAfterOrdersReturn),
        () -> assertEquals(customDate, dashboardAfterOrdersReturnStart),
        () -> assertEquals(customDate, dashboardAfterOrdersReturnEnd),
        () -> assertEquals(baseUrl + "/dashboard", dashboardAfterResetUrl),
        () -> assertEquals(null, dashboardStorageAfterReset),
        () -> assertEquals(defaultStart, page.locator("#startDate").inputValue()),
        () -> assertEquals(defaultEnd, page.locator("#endDate").inputValue()));
  }

  /** Verifies Orders filters survive refresh, module navigation, and a filtered second page. */
  @Test
  void ordersCustomFilters_surviveNavigationRefreshAndFilteredPagination() {
    login(userTenant);
    page.getByRole(AriaRole.LINK,
        new com.microsoft.playwright.Page.GetByRoleOptions().setName("Orders")).click();
    String today = LocalDate.now().toString();
    String search = userTenant.orderSearchValue.substring(0,
        userTenant.orderSearchValue.lastIndexOf('-') + 1);

    page.locator("#startDate").fill(today);
    page.locator("#endDate").fill(today);
    page.getByTitle("Apply Date Filter").click();
    page.locator(".om-list-toolbar form.d-flex input[name='search']").fill(search);
    page.getByRole(AriaRole.BUTTON,
        new com.microsoft.playwright.Page.GetByRoleOptions().setName("Search")).click();
    page.waitForFunction(
        "value => new URL(window.location.href).searchParams.get('search') === value", search);

    Locator rows = page.locator("table.unified-table tbody tr");
    assertEquals(PAGE_SIZE, rows.count());
    assertTrue(page.url().contains("startDate=" + today));
    assertTrue(page.url().contains("endDate=" + today));
    assertTrue(page.url().contains("search=" + search));

    page.locator("nav[aria-label='Order pagination']").getByRole(AriaRole.LINK,
        new Locator.GetByRoleOptions().setName("2").setExact(true)).click();
    String pageTwoUrl = page.url();
    assertTrue(pageTwoUrl.contains("page=1"));
    assertTrue(pageTwoUrl.contains("startDate=" + today));
    assertTrue(pageTwoUrl.contains("endDate=" + today));
    assertTrue(pageTwoUrl.contains("search=" + search));
    assertEquals(1, rows.count());
    assertTrue(rows.first().innerText().contains(userTenant.orderSearchValue));
    assertEquals(today, page.locator("#startDate").inputValue());
    assertEquals(today, page.locator("#endDate").inputValue());
    assertEquals(search,
        page.locator(".om-list-toolbar form.d-flex input[name='search']").inputValue());

    page.reload();
    String refreshedUrl = page.url();
    assertTrue(refreshedUrl.contains("page=1"));
    assertEquals(today, page.locator("#startDate").inputValue());
    assertEquals(today, page.locator("#endDate").inputValue());
    assertEquals(search,
        page.locator(".om-list-toolbar form.d-flex input[name='search']").inputValue());
    assertEquals(1, rows.count());
    assertTrue(rows.first().innerText().contains(userTenant.orderSearchValue));

    page.getByRole(AriaRole.LINK,
        new com.microsoft.playwright.Page.GetByRoleOptions().setName("Clients")).click();
    page.getByRole(AriaRole.LINK,
        new com.microsoft.playwright.Page.GetByRoleOptions().setName("Orders")).click();
    String afterClientsUrl = page.url();
    assertOrdersFiltersVisible(today, search, 1);

    page.getByRole(AriaRole.LINK,
        new com.microsoft.playwright.Page.GetByRoleOptions().setName("Vendors")).click();
    page.getByRole(AriaRole.LINK,
        new com.microsoft.playwright.Page.GetByRoleOptions().setName("Orders")).click();
    String afterVendorsUrl = page.url();
    assertOrdersFiltersVisible(today, search, 1);

    assertAll("Orders filter persistence and pagination",
        () -> assertTrue(afterClientsUrl.contains("startDate=" + today)
            && afterClientsUrl.contains("search=" + search), afterClientsUrl),
        () -> assertTrue(afterVendorsUrl.contains("startDate=" + today)
            && afterVendorsUrl.contains("search=" + search), afterVendorsUrl),
        () -> assertTrue(pageTwoUrl.contains("page=1"), pageTwoUrl),
        () -> assertTrue(refreshedUrl.contains("page=1"), refreshedUrl));
  }

  /** Verifies deterministic creation ordering and graceful malformed date handling. */
  @Test
  void ordersCreationOrderingAndMalformedDates_areStableAndHandled() {
    login(userTenant);
    Long companyId = jdbcTemplate.queryForObject(
        "SELECT company_id FROM users WHERE username = ?", Long.class, userTenant.username);
    String marker = "E2E-SORT-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    List<String> expectedOrder = new ArrayList<>();
    List<Long> ids = new ArrayList<>();
    String[] labels = {"OLDER", "TIE-FIRST", "TIE-SECOND", "NEWEST", "NULL-FIRST", "NULL-LAST"};
    for (String label : labels) {
      String poOrderNo = marker + "-" + label;
      ids.add(insertOrder(companyId, null, "Sort fixture", poOrderNo, LocalDate.now()));
      expectedOrder.add(poOrderNo);
    }
    jdbcTemplate.update("UPDATE orders SET created_at = ? WHERE id = ?",
        OffsetDateTime.parse("2026-02-01T20:45:00Z"), ids.get(0));
    jdbcTemplate.update("UPDATE orders SET created_at = ? WHERE id = ?",
        OffsetDateTime.parse("2026-02-02T00:00:00Z"), ids.get(1));
    jdbcTemplate.update("UPDATE orders SET created_at = ? WHERE id = ?",
        OffsetDateTime.parse("2026-02-02T00:00:00Z"), ids.get(2));
    jdbcTemplate.update("UPDATE orders SET created_at = ? WHERE id = ?",
        OffsetDateTime.parse("2026-02-03T00:00:00Z"), ids.get(3));

    page.navigate(baseUrl + "/orders?search=" + marker);
    List<String> actualOrder = page.locator("table.unified-table tbody tr td:nth-child(3)")
        .allTextContents();
    assertEquals(List.of(expectedOrder.get(3), expectedOrder.get(2), expectedOrder.get(1),
        expectedOrder.get(0), expectedOrder.get(5), expectedOrder.get(4)), actualOrder);
    List<String> createdOnValues = page.locator("table.unified-table tbody tr td:nth-child(8)")
        .allTextContents();
    assertEquals(List.of("03 Feb 2026, 05:30 IST", "02 Feb 2026, 05:30 IST",
        "02 Feb 2026, 05:30 IST", "02 Feb 2026, 02:15 IST", "—", "—"), createdOnValues);

    page.navigate(baseUrl + "/orders?startDate=not-a-date&endDate=2026-02-03&search=" + marker);
    assertTrue(page.locator("[role='alert']").innerText().contains("yyyy-MM-dd"));
    assertEquals("", page.locator("#startDate").inputValue());
    assertEquals("", page.locator("#endDate").inputValue());
    assertEquals("", page.locator(".om-list-toolbar form.d-flex input[name='search']")
        .inputValue());
    assertTrue(page.locator("body").innerText().contains("Total Orders:"));
    assertEquals(PAGE_SIZE, page.locator("table.unified-table tbody tr").count());
    assertEquals(userTenant.orderIds.size() + 1 + ids.size(),
        Integer.parseInt(page.locator(".unified-card-body p strong").innerText()));
    assertFalse(page.locator("body").innerText().contains(adminTenant.orderSearchValue));
  }

  /** Checks restored Orders controls and the expected count on the first filtered page. */
  private void assertOrdersFiltersVisible(String date, String search, int expectedRows) {
    assertEquals(date, page.locator("#startDate").inputValue());
    assertEquals(date, page.locator("#endDate").inputValue());
    assertEquals(search,
        page.locator(".om-list-toolbar form.d-flex input[name='search']").inputValue());
    Locator rows = page.locator("table.unified-table tbody tr");
    assertEquals(expectedRows, rows.count());
    assertTrue(rows.allTextContents().stream().allMatch(row -> row.contains(search)));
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
      assertTrue(table.locator("tbody").innerText().contains("ITEM 3 [2]"));
      assertTrue(table.locator("tbody").innerText().contains("ITEM 4 [2]"));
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
    assertEquals("Orders".equals(navLabel) ? 2 : 1,
        page.locator(tableSelector + " tbody tr").count());
    assertTrue(
        page.locator(tableSelector).innerText().contains(tenant.moduleMarkerPrefix(navLabel)));
    assertFalse(
        page.locator(tableSelector).innerText().contains(otherTenant.moduleMarkerPrefix(navLabel)));
    if ("Orders".equals(navLabel)) {
      assertTrue(page.locator(tableSelector).innerText().contains("ITEM 1 [2]"));
      assertTrue(page.locator(tableSelector).innerText().contains("ITEM 2 [2]"));
      assertFalse(page.locator(tableSelector).innerText().contains(otherTenant.orderSearchValue));
    }

    page.navigate(baseUrl + path);
    Locator searchInput =
        page.locator("form[method='get'][action='" + path + "'] input[type='text'][name='search']");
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
