package com.example.ordermanager.platform.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;
import org.junit.jupiter.api.Test;

/** Checks session-cookie settings kept in the committed runtime profiles. */
class SessionCookieProfileConfigurationTest {

  /** Confirms all runtime profiles retain server timeout and browser-session cookie semantics. */
  @Test
  void runtimeProfiles_keepTimeoutAndCookieSecurityWithoutPersistentMaxAge() throws IOException {
    assertProfile("application-dev.properties", "false");
    assertProfile("application-qa.properties", "false");
    assertProfile("application-prod.properties", "true");
  }

  /** Asserts timeout, cookie persistence, HTTP-only, and secure settings for one profile. */
  private void assertProfile(String resourceName, String secureValue) throws IOException {
    Properties properties = new Properties();
    try (InputStream stream = getClass().getClassLoader().getResourceAsStream(resourceName)) {
      if (stream == null) {
        throw new IOException("Missing configuration resource: " + resourceName);
      }
      properties.load(stream);
    }
    assertEquals("30m", properties.getProperty("server.servlet.session.timeout"), resourceName);
    assertNull(properties.getProperty("server.servlet.session.cookie.max-age"), resourceName);
    assertEquals("true", properties.getProperty("server.servlet.session.cookie.http-only"),
        resourceName);
    assertEquals(secureValue, properties.getProperty("server.servlet.session.cookie.secure"),
        resourceName);
  }
}
