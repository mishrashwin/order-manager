package com.example.ordermanager.e2e.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.ordermanager.OrderManagerApplication;
import com.example.ordermanager.e2e.E2EDatabaseGuard;
import com.example.ordermanager.e2e.E2ENetworkIsolationConfiguration;
import com.example.ordermanager.e2e.PlaywrightTestBase;
import com.example.ordermanager.e2e.pages.LoginPage;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;

/** Exercises tenant-scoped edit URLs through the real application and Chromium. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    classes = OrderManagerApplication.class)
@ActiveProfiles("e2e")
@ContextConfiguration(initializers = E2EDatabaseGuard.class)
@Import(E2ENetworkIsolationConfiguration.class)
class TenantEditLookupSecurityE2EIT extends PlaywrightTestBase {

  private static final String TEST_PASSWORD = "e2e-only-password";

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @Autowired
  private PasswordEncoder passwordEncoder;

  private String username;
  private String clientOwn;
  private String clientForeign;
  private String productOwn;
  private String productForeign;
  private String vendorOwn;
  private String vendorForeign;
  private Long ownClientId;
  private Long foreignClientId;
  private Long ownProductId;
  private Long foreignProductId;
  private Long ownVendorId;
  private Long foreignVendorId;

  /** Inserts two synthetic tenants, users, and distinct records for the edit route checks. */
  @BeforeEach
  void createSyntheticTenantRecords() {
    String unique = UUID.randomUUID().toString().replace("-", "");
    username = "e2e-edit-user-" + unique;
    Long ownCompanyId = createCompany("Own", unique);
    Long foreignCompanyId = createCompany("Foreign", unique);
    createUser(ownCompanyId, username, unique);

    clientOwn = "OWN-CLIENT-" + unique;
    clientForeign = "FOREIGN-CLIENT-" + unique;
    ownClientId = jdbcTemplate.queryForObject(
        "INSERT INTO clients (name, company_id) VALUES (?, ?) RETURNING id", Long.class, clientOwn,
        ownCompanyId);
    foreignClientId = jdbcTemplate.queryForObject(
        "INSERT INTO clients (name, company_id) VALUES (?, ?) RETURNING id", Long.class,
        clientForeign, foreignCompanyId);

    vendorOwn = "OWN-VENDOR-" + unique;
    vendorForeign = "FOREIGN-VENDOR-" + unique;
    ownVendorId = jdbcTemplate.queryForObject(
        "INSERT INTO vendors (company_name, company_id) VALUES (?, ?) RETURNING id", Long.class,
        vendorOwn, ownCompanyId);
    foreignVendorId = jdbcTemplate.queryForObject(
        "INSERT INTO vendors (company_name, company_id) VALUES (?, ?) RETURNING id", Long.class,
        vendorForeign, foreignCompanyId);

    productOwn = "OWN-PRODUCT-" + unique;
    productForeign = "FOREIGN-PRODUCT-" + unique;
    ownProductId = jdbcTemplate.queryForObject(
        "INSERT INTO products (name, company_id) VALUES (?, ?) RETURNING id", Long.class,
        productOwn, ownCompanyId);
    foreignProductId = jdbcTemplate.queryForObject(
        "INSERT INTO products (name, company_id) VALUES (?, ?) RETURNING id", Long.class,
        productForeign, foreignCompanyId);
  }

  /** Confirms the owned Client form loads while a foreign Client URL returns to its list. */
  @Test
  void clientEditUrl_isCompanyScoped() {
    loginAsOwnTenant();
    page.navigate(baseUrl + "/clients/edit/" + ownClientId);
    assertEquals(clientOwn, page.locator("[name='name']").inputValue());

    page.navigate(baseUrl + "/clients/edit/" + foreignClientId);
    assertTrue(page.url().endsWith("/clients"));
    assertEquals(0, page.getByText(clientForeign,
        new com.microsoft.playwright.Page.GetByTextOptions().setExact(true)).count());
  }

  /** Confirms the owned Product form loads while a foreign Product URL returns to its list. */
  @Test
  void productEditUrl_isCompanyScoped() {
    loginAsOwnTenant();
    page.navigate(baseUrl + "/products/edit/" + ownProductId);
    assertEquals(productOwn, page.locator("[name='name']").inputValue());

    page.navigate(baseUrl + "/products/edit/" + foreignProductId);
    assertTrue(page.url().endsWith("/products"));
    assertEquals(0, page.getByText(productForeign,
        new com.microsoft.playwright.Page.GetByTextOptions().setExact(true)).count());
  }

  /** Confirms the owned Vendor form loads while a foreign Vendor URL returns to its list. */
  @Test
  void vendorEditUrl_isCompanyScoped() {
    loginAsOwnTenant();
    page.navigate(baseUrl + "/vendors/edit/" + ownVendorId);
    assertEquals(vendorOwn, page.locator("[name='companyName']").inputValue());

    page.navigate(baseUrl + "/vendors/edit/" + foreignVendorId);
    assertTrue(page.url().endsWith("/vendors"));
    assertEquals(0, page.getByText(vendorForeign,
        new com.microsoft.playwright.Page.GetByTextOptions().setExact(true)).count());
  }

  /** Creates an approved synthetic Company in the E2E database. */
  private Long createCompany(String label, String unique) {
    return jdbcTemplate.queryForObject(
        "INSERT INTO companies (name, active, approval_status) VALUES (?, TRUE, 'APPROVED') "
            + "RETURNING id",
        Long.class, "E2E " + label + " Company " + unique);
  }

  /** Creates a login-enabled tenant user for the owned synthetic Company. */
  private void createUser(Long companyId, String login, String unique) {
    jdbcTemplate.update(
        "INSERT INTO users (first_name, last_name, username, email, mobile_number, password, "
            + "role, enabled, account_active, company_id) VALUES (?, ?, ?, ?, ?, ?, 'USER', TRUE, "
            + "TRUE, ?)",
        "E2E", "User", login, "e2e-edit-" + unique + "@example.invalid",
        "9" + unique.substring(0, 9), passwordEncoder.encode(TEST_PASSWORD), companyId);
  }

  /** Authenticates with the real login form before direct edit URL navigation. */
  private void loginAsOwnTenant() {
    LoginPage loginPage = new LoginPage(page);
    loginPage.open(baseUrl);
    loginPage.login(username, TEST_PASSWORD);
    page.waitForURL(baseUrl + "/dashboard");
  }
}
