package com.example.ordermanager.e2e.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.ordermanager.OrderManagerApplication;
import com.example.ordermanager.e2e.E2EDatabaseGuard;
import com.example.ordermanager.e2e.E2ENetworkIsolationConfiguration;
import com.example.ordermanager.e2e.PlaywrightTestBase;
import com.example.ordermanager.e2e.pages.LoginPage;
import com.microsoft.playwright.options.AriaRole;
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

/** Exercises the real Spring Security authentication and session flow in Chromium. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    classes = OrderManagerApplication.class)
@ActiveProfiles("e2e")
@ContextConfiguration(initializers = E2EDatabaseGuard.class)
@Import(E2ENetworkIsolationConfiguration.class)
class AuthenticationE2EIT extends PlaywrightTestBase {

  private static final String TEST_PASSWORD = "e2e-only-password";

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @Autowired
  private PasswordEncoder passwordEncoder;

  private String username;

  /** Inserts one unique approved tenant and enabled user into the isolated E2E database. */
  @BeforeEach
  void createSyntheticTenantUser() {
    String unique = UUID.randomUUID().toString().replace("-", "");
    username = "e2e-user-" + unique;
    String companyName = "E2E Company " + unique;
    String email = "e2e-" + unique + "@example.invalid";
    String mobile = "9" + unique.substring(0, 9);
    Long companyId = jdbcTemplate.queryForObject(
        "INSERT INTO companies (name, active, approval_status) VALUES (?, TRUE, 'APPROVED') "
            + "RETURNING id",
        Long.class, companyName);
    jdbcTemplate.update(
        "INSERT INTO users (first_name, last_name, username, email, mobile_number, "
            + "password, role, enabled, account_active, company_id) "
            + "VALUES (?, ?, ?, ?, ?, ?, 'USER', TRUE, TRUE, ?)",
        "E2E", "User", username, email, mobile, passwordEncoder.encode(TEST_PASSWORD), companyId);
  }

  /** Confirms that the public login page presents the real credential form. */
  @Test
  void loginPage_rendersCredentialForm() {
    new LoginPage(page).open(baseUrl);
    assertTrue(page.getByPlaceholder("Username").isVisible());
    assertTrue(page.getByPlaceholder("Password").isVisible());
    assertTrue(page.getByRole(AriaRole.BUTTON,
        new com.microsoft.playwright.Page.GetByRoleOptions().setName("Log In")).isVisible());
  }

  /** Confirms valid synthetic tenant credentials reach the tenant dashboard. */
  @Test
  void validTenantCredentials_reachDashboard() {
    LoginPage loginPage = new LoginPage(page);
    loginPage.open(baseUrl);
    loginPage.login(username, TEST_PASSWORD);
    page.waitForURL(baseUrl + "/dashboard");
    assertEquals(baseUrl + "/dashboard", page.url());
  }

  /** Confirms invalid credentials show the application's login error state. */
  @Test
  void invalidCredentials_returnToLoginWithError() {
    LoginPage loginPage = new LoginPage(page);
    loginPage.open(baseUrl);
    loginPage.login(username, "incorrect-password");
    page.waitForURL("**/login*error*");
    assertTrue(page.getByRole(AriaRole.ALERT).isVisible());
  }

  /** Confirms an unauthenticated browser is redirected from a protected tenant route. */
  @Test
  void anonymousDashboardVisit_redirectsToLogin() {
    page.navigate(baseUrl + "/dashboard");
    page.waitForURL("**/login");
    assertTrue(page.url().endsWith("/login"));
  }

  /** Confirms logout invalidates the session for subsequent protected navigation. */
  @Test
  void logout_invalidatesSession() {
    LoginPage loginPage = new LoginPage(page);
    loginPage.open(baseUrl);
    loginPage.login(username, TEST_PASSWORD);
    page.waitForURL(baseUrl + "/dashboard");
    page.getByRole(AriaRole.BUTTON,
        new com.microsoft.playwright.Page.GetByRoleOptions().setName("Logout")).click();
    page.waitForURL("**/login*logout*");
    page.navigate(baseUrl + "/dashboard");
    page.waitForURL("**/login");
    assertTrue(page.url().endsWith("/login"));
  }
}
