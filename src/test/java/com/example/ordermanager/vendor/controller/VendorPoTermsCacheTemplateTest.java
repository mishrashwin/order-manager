package com.example.ordermanager.vendor.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class VendorPoTermsCacheTemplateTest {

  private static final Path TEMPLATE_PATH =
      Path.of("src", "main", "resources", "templates", "vendors", "list.html");

  /** Locks page-memory caching, retryable shared reads, and save-only cache replacement. */
  @Test
  void termsSettings_usePageCacheAndOnlyReplaceItAfterSuccessfulSave() throws IOException {
    String template = Files.readString(TEMPLATE_PATH, StandardCharsets.UTF_8);
    int cacheStart = template.indexOf("let vendorPoTermsSettingsCache = null;");
    int modalHandlerStart = template.indexOf("document.addEventListener('show.bs.modal'");
    int submitHandlerStart = template.indexOf("document.addEventListener('submit'");
    int saveSuccessCheck = template.indexOf("if (!data.success) throw", submitHandlerStart);
    int saveCacheUpdate = template.indexOf(
        "vendorPoTermsSettingsCache = { enabled: toggle.checked, terms: savedTerms };",
        submitHandlerStart);

    assertThat(cacheStart).isPositive();
    assertThat(modalHandlerStart).isGreaterThan(cacheStart);
    assertThat(submitHandlerStart).isGreaterThan(modalHandlerStart);

    String cacheLoader = template.substring(cacheStart, modalHandlerStart);
    assertThat(cacheLoader)
        .contains("if (vendorPoTermsSettingsCache !== null)",
            "if (vendorPoTermsSettingsRequest !== null)", "fetch('/vendor/pos/terms-conditions')",
            "if (!response.ok)")
        .contains("if (vendorPoTermsSettingsRequest === request)")
        .doesNotContain("localStorage", "sessionStorage");

    String modalHandler = template.substring(modalHandlerStart, submitHandlerStart);
    assertThat(modalHandler).contains("getVendorPoTermsSettings()",
        "showSequence !== vendorPoTermsModalShowSequence");

    assertThat(saveSuccessCheck).isPositive();
    assertThat(saveCacheUpdate).isGreaterThan(saveSuccessCheck);
    assertThat(template.substring(submitHandlerStart, saveCacheUpdate))
        .contains("vendorPoTermsSettingsGeneration++");
  }
}
