package com.example.ordermanager.e2e;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.Tracing;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.extension.TestExecutionExceptionHandler;
import org.springframework.beans.factory.annotation.Value;

/** Provides one Chromium process and a fresh, traced browser context for each E2E test. */
public abstract class PlaywrightTestBase {

  private static Playwright playwright;
  private static Browser browser;

  @Value("${local.server.port}")
  private int serverPort;

  protected BrowserContext browserContext;
  protected Page page;
  protected String baseUrl;

  @RegisterExtension
  final FailureArtifactExtension failureArtifactExtension = new FailureArtifactExtension();

  /** Starts the single Chromium process shared by the class's isolated test contexts. */
  @BeforeAll
  static void startBrowser() {
    playwright = Playwright.create();
    browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(true));
  }

  /** Creates a fresh context, starts tracing, and blocks browser requests outside the local app. */
  @BeforeEach
  void createIsolatedBrowserContext() {
    baseUrl = "http://127.0.0.1:" + serverPort;
    browserContext = browser.newContext();
    browserContext.tracing()
        .start(new Tracing.StartOptions().setScreenshots(true).setSnapshots(true).setSources(true));
    page = browserContext.newPage();
    page.route("**/*", route -> {
      String requestUrl = route.request().url();
      if (requestUrl.startsWith(baseUrl + "/") || requestUrl.equals(baseUrl)) {
        route.resume();
      } else {
        route.abort();
      }
    });
  }

  /** Closes the isolated browser context after the test and any failure artifacts. */
  @AfterEach
  void closeBrowserContext() {
    if (browserContext != null) {
      browserContext.close();
      browserContext = null;
    }
  }

  /** Closes Chromium and Playwright after all tests in the class complete. */
  @AfterAll
  static void closeBrowser() {
    if (browser != null) {
      browser.close();
    }
    if (playwright != null) {
      playwright.close();
    }
  }

  /** Saves screenshot and trace artifacts before a failing test context is closed. */
  private void captureFailureArtifacts(ExtensionContext context, Throwable failure) {
    try {
      Path outputDirectory = Path.of("target", "e2e-artifacts");
      Files.createDirectories(outputDirectory);
      String artifactName = context.getRequiredTestClass().getSimpleName() + "-"
          + context.getRequiredTestMethod().getName() + "-" + UUID.randomUUID();
      if (page != null && !page.isClosed()) {
        try {
          page.screenshot(new Page.ScreenshotOptions()
              .setPath(outputDirectory.resolve(artifactName + ".png")).setFullPage(true));
        } catch (Exception screenshotException) {
          failure.addSuppressed(screenshotException);
        }
      }
      if (browserContext != null) {
        try {
          browserContext.tracing().stop(
              new Tracing.StopOptions().setPath(outputDirectory.resolve(artifactName + ".zip")));
        } catch (Exception traceException) {
          failure.addSuppressed(traceException);
        }
      }
    } catch (Exception artifactException) {
      failure.addSuppressed(artifactException);
    }
  }

  /** Captures diagnostics on failure before regular after-each cleanup runs. */
  private final class FailureArtifactExtension implements TestExecutionExceptionHandler {

    /** Saves diagnostics and rethrows the original test failure. */
    @Override
    public void handleTestExecutionException(ExtensionContext context, Throwable throwable)
        throws Throwable {
      captureFailureArtifacts(context, throwable);
      throw throwable;
    }
  }
}
