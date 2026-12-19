package com.example.ordermanager.e2e.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.ordermanager.OrderManagerApplication;
import com.example.ordermanager.e2e.E2EDatabaseGuard;
import com.example.ordermanager.e2e.E2ENetworkIsolationConfiguration;
import com.example.ordermanager.e2e.PlaywrightTestBase;
import com.example.ordermanager.e2e.pages.LoginPage;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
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
    classes = OrderManagerApplication.class,
    properties = {"app.session-heartbeat.interval-ms=250",
        "app.session-heartbeat.active-window-ms=1000",
        "app.session-heartbeat.request-timeout-ms=400",
        "app.session-heartbeat.retry-base-delay-ms=100", "app.session-heartbeat.max-retries=2",
        "app.owner.username=e2e-owner", "app.owner.password=e2e-owner-password",
        "app.owner.email=e2e-owner@example.invalid"})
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

  /** Confirms the authenticated shared layout loads the centralized heartbeat script. */
  @Test
  void tenantLayout_sendsHeartbeatWhileRecentlyActive() {
    AtomicBoolean heartbeatSeen = new AtomicBoolean();
    page.onRequest(request -> {
      if (request.url().contains("/session/heartbeat")) {
        heartbeatSeen.set(true);
      }
    });
    LoginPage loginPage = new LoginPage(page);
    loginPage.open(baseUrl);
    loginPage.login(username, TEST_PASSWORD);
    page.waitForURL(baseUrl + "/dashboard");
    page.mouse().move(50, 50);
    assertTrue(page.locator("script[src*='session-heartbeat']").count() > 0);
    page.waitForTimeout(1500);
    assertTrue(heartbeatSeen.get());
  }

  /** Confirms OWNER pages render the same centralized heartbeat integration. */
  @Test
  void ownerLayout_loadsHeartbeatScript() {
    LoginPage loginPage = new LoginPage(page);
    loginPage.open(baseUrl);
    loginPage.login("e2e-owner", "e2e-owner-password");
    page.waitForURL(baseUrl + "/owner/dashboard");
    assertTrue(page.locator("script[src*='session-heartbeat']").count() > 0);
  }

  /** Confirms idle tabs stop requests and resumed input triggers a prompt heartbeat. */
  @Test
  void heartbeat_idleStopsAndUserInputResumesRequests() {
    java.util.concurrent.atomic.AtomicInteger heartbeatCount =
        new java.util.concurrent.atomic.AtomicInteger();
    page.onRequest(request -> {
      if (request.url().contains("/session/heartbeat")) {
        heartbeatCount.incrementAndGet();
      }
    });
    LoginPage loginPage = new LoginPage(page);
    loginPage.open(baseUrl);
    loginPage.login(username, TEST_PASSWORD);
    page.waitForURL(baseUrl + "/dashboard");
    page.mouse().move(50, 50);
    page.evaluate("() => { const input = document.createElement('input'); input.id = 'heartbeat-test-input'; document.body.appendChild(input); }");
    page.waitForTimeout(1900);
    int idleCount = heartbeatCount.get();
    assertTrue(idleCount > 0);
    page.waitForTimeout(500);
    assertEquals(idleCount, heartbeatCount.get());
    page.locator("#heartbeat-test-input").fill("resumed");
    page.waitForTimeout(100);
    assertTrue(heartbeatCount.get() > idleCount);
  }

  /** Confirms a 401 stops heartbeats and leaves current form contents in the DOM. */
  @Test
  void heartbeatUnauthorized_notifiesWithoutDiscardingInputOrRetrying() {
    java.util.concurrent.atomic.AtomicInteger heartbeatCount =
        new java.util.concurrent.atomic.AtomicInteger();
    page.route("**/session/heartbeat", route -> {
      heartbeatCount.incrementAndGet();
      route.fulfill(new com.microsoft.playwright.Route.FulfillOptions().setStatus(401));
    });
    LoginPage loginPage = new LoginPage(page);
    loginPage.open(baseUrl);
    loginPage.login(username, TEST_PASSWORD);
    page.waitForURL(baseUrl + "/dashboard");
    page.evaluate("() => { const input = document.createElement('input'); input.id = 'unsaved-value'; input.value = 'keep this'; document.body.appendChild(input); input.dispatchEvent(new Event('input', { bubbles: true })); }");
    page.getByRole(AriaRole.ALERT).waitFor();
    assertEquals("keep this", page.locator("#unsaved-value").inputValue());
    assertFalse(page.locator("#navbar-user-greeting").isVisible());
    assertFalse(page.locator("#navbar-logout").isVisible());
    page.waitForTimeout(600);
    assertEquals(1, heartbeatCount.get());
    assertEquals(baseUrl + "/dashboard", page.url());
  }

  /** Verifies bounded retries on network failure without presenting an expiration notice. */
  @Test
  void heartbeatNetworkFailure_retriesBoundedlyWithoutExpiryNotice() {
    AtomicInteger heartbeatCount = new AtomicInteger();
    page.route("**/session/heartbeat", route -> {
      heartbeatCount.incrementAndGet();
      route.abort();
    });
    loginTenantAndActivatePage();
    page.waitForTimeout(900);
    assertEquals(3, heartbeatCount.get());
    assertEquals(0, page.locator("#session-expired-notice").count());
  }

  /** Verifies request timeouts release in-flight state and stop after the configured retry limit. */
  @Test
  void heartbeatTimeout_retriesBoundedlyWithoutExpiryNotice() {
    page.addInitScript("(() => { const nativeFetch = window.fetch.bind(window); "
        + "window.__heartbeatCalls = 0; window.fetch = (url, options = {}) => { "
        + "if (String(url).includes('/session/heartbeat')) { window.__heartbeatCalls += 1; "
        + "return new Promise((resolve, reject) => options.signal.addEventListener('abort', "
        + "() => reject(new DOMException('Request timed out', 'AbortError')), { once: true })); } "
        + "return nativeFetch(url, options); }; })();");
    loginTenantAndActivatePage();
    page.waitForTimeout(800);
    page.mouse().move(60, 50);
    page.waitForTimeout(700);
    assertEquals(3, ((Number) page.evaluate("() => window.__heartbeatCalls")).intValue());
    assertEquals(0, page.locator("#session-expired-notice").count());
  }

  /** Verifies a late 401 response after logout initiation cannot show an expiration notice. */
  @Test
  void heartbeatLateUnauthorizedResponseAfterLogoutIsIgnored() {
    page.addInitScript("(() => { const nativeFetch = window.fetch.bind(window); "
        + "window.__resolveHeartbeat = null; window.fetch = (url, options = {}) => { "
        + "if (String(url).includes('/session/heartbeat')) return new Promise(resolve => { "
        + "window.__resolveHeartbeat = () => resolve(new Response(null, { status: 401 })); }); "
        + "return nativeFetch(url, options); }; })();");
    loginTenantAndActivatePage();
    page.waitForFunction("() => window.__resolveHeartbeat !== null");
    page.evaluate("() => { const form = document.querySelector('form[action$=\\\"/logout\\\"]'); "
        + "form.addEventListener('submit', event => event.preventDefault(), { once: true }); "
        + "form.requestSubmit(); window.__resolveHeartbeat(); }");
    page.waitForTimeout(100);
    assertEquals(0, page.locator("#session-expired-notice").count());
  }

  /** Verifies two tabs share auth while an idle tab stays quiet and reports one later 401. */
  @Test
  void multiTab_sharedSessionIdleTabExpiresOnceOnNextHeartbeat() {
    AtomicInteger activeTabHeartbeats = new AtomicInteger();
    page.onRequest(request -> {
      if (request.url().contains("/session/heartbeat")) activeTabHeartbeats.incrementAndGet();
    });
    loginTenantAndActivatePage();
    page.waitForTimeout(400);
    assertTrue(activeTabHeartbeats.get() > 0);

    Page idleTab = browserContext.newPage();
    restrictExternalRequests(idleTab);
    AtomicInteger idleTabHeartbeats = new AtomicInteger();
    AtomicInteger idleTabUnauthorizedResponses = new AtomicInteger();
    idleTab.onRequest(request -> {
      if (request.url().contains("/session/heartbeat")) idleTabHeartbeats.incrementAndGet();
    });
    idleTab.onResponse(response -> {
      if (response.url().contains("/session/heartbeat") && response.status() == 401) {
        idleTabUnauthorizedResponses.incrementAndGet();
      }
    });
    idleTab.navigate(baseUrl + "/dashboard");
    idleTab.waitForURL(baseUrl + "/dashboard");
    assertTrue(idleTab.locator("script[src*='session-heartbeat']").count() > 0);
    page.bringToFront();
    idleTab.waitForTimeout(1200);
    assertEquals(0, idleTabHeartbeats.get());

    page.getByRole(AriaRole.BUTTON,
        new com.microsoft.playwright.Page.GetByRoleOptions().setName("Logout")).click();
    page.waitForURL("**/login*logout*");
    idleTab.bringToFront();
    idleTab.mouse().move(50, 50);
    idleTab.waitForTimeout(400);
    assertEquals(1, idleTabHeartbeats.get());
    assertEquals(1, idleTabUnauthorizedResponses.get());
    assertEquals(1, idleTab.locator("#session-expired-notice").count());
    idleTab.waitForTimeout(800);
    assertEquals(1, idleTabHeartbeats.get());
    assertEquals(1, idleTab.locator("#session-expired-notice").count());
  }

  /** Logs in the synthetic tenant and records recent visible-page interaction. */
  private void loginTenantAndActivatePage() {
    LoginPage loginPage = new LoginPage(page);
    loginPage.open(baseUrl);
    loginPage.login(username, TEST_PASSWORD);
    page.waitForURL(baseUrl + "/dashboard");
    page.mouse().move(50, 50);
  }

  /** Restricts a secondary browser tab to local app resources like the shared test page. */
  private void restrictExternalRequests(Page targetPage) {
    targetPage.route("**/*", route -> {
      String requestUrl = route.request().url();
      if (requestUrl.startsWith(baseUrl + "/") || requestUrl.equals(baseUrl)) {
        route.resume();
      } else {
        route.abort();
      }
    });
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
    java.util.concurrent.atomic.AtomicInteger heartbeatCount =
        new java.util.concurrent.atomic.AtomicInteger();
    page.onRequest(request -> {
      if (request.url().contains("/session/heartbeat")) {
        heartbeatCount.incrementAndGet();
      }
    });
    LoginPage loginPage = new LoginPage(page);
    loginPage.open(baseUrl);
    loginPage.login(username, TEST_PASSWORD);
    page.waitForURL(baseUrl + "/dashboard");
    page.mouse().move(50, 50);
    page.waitForTimeout(400);
    page.getByRole(AriaRole.BUTTON,
        new com.microsoft.playwright.Page.GetByRoleOptions().setName("Logout")).click();
    page.waitForURL("**/login*logout*");
    assertEquals(0, page.locator("script[src*='session-heartbeat']").count());
    int countAfterLogout = heartbeatCount.get();
    page.waitForTimeout(400);
    assertEquals(countAfterLogout, heartbeatCount.get());
    page.navigate(baseUrl + "/dashboard");
    page.waitForURL("**/login");
    assertTrue(page.url().endsWith("/login"));
  }
}
