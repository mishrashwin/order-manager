package com.example.ordermanager.vendor.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class VendorListRequestFlowTemplateTest {

  private static final Path TEMPLATE_PATH =
      Path.of("src", "main", "resources", "templates", "vendors", "list.html");

  /** Ensures hash navigation delegates the initial PO load to the tab event only. */
  @Test
  void vendorPoHashNavigation_usesSingleTabLoadPath() throws IOException {
    String template = Files.readString(TEMPLATE_PATH, StandardCharsets.UTF_8);
    int tabHandlerStart = template.indexOf("tabEl.addEventListener('shown.bs.tab'");
    int hashHandlerStart = template.indexOf("if (window.location.hash === '#vendor-po'");
    int hashHandlerEnd = template.indexOf("// Bulk upload modal file handling", hashHandlerStart);

    assertThat(tabHandlerStart).isPositive();
    assertThat(hashHandlerStart).isGreaterThan(tabHandlerStart);
    assertThat(hashHandlerEnd).isGreaterThan(hashHandlerStart);
    assertThat(template.substring(tabHandlerStart, hashHandlerStart))
        .contains("loadVendorPoList(0)");
    assertThat(template.substring(hashHandlerStart, hashHandlerEnd))
        .contains("tab.show()", "toggleHeaderButtons('vendor-po')")
        .doesNotContain("loadVendorPoList(");
  }
}
