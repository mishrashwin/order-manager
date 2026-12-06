package com.example.ordermanager.e2e;

import java.net.URI;
import java.util.Arrays;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Environment;

/** Rejects E2E startup unless Spring resolves to the dedicated local database and profile. */
public final class E2EDatabaseGuard
    implements ApplicationContextInitializer<ConfigurableApplicationContext> {

  private static final String REQUIRED_DATABASE = "order_manager_e2e";
  private static final String JDBC_PREFIX = "jdbc:postgresql:";

  /** Validates the resolved Spring environment before the application context is refreshed. */
  @Override
  public void initialize(ConfigurableApplicationContext applicationContext) {
    Environment environment = applicationContext.getEnvironment();
    String expectedPortValue = environment.getProperty("E2E_DB_PORT", "5432");
    int expectedPort;
    try {
      expectedPort = Integer.parseInt(expectedPortValue);
    } catch (NumberFormatException exception) {
      throw new IllegalStateException("E2E_DB_PORT must be a valid local PostgreSQL port.",
          exception);
    }
    validate(environment.getProperty("spring.datasource.url"), environment.getActiveProfiles(),
        expectedPort);
  }

  /** Rejects non-E2E profiles and datasource URLs outside the dedicated loopback database. */
  static void validate(String jdbcUrl, String[] activeProfiles, int expectedPort) {
    if (!Arrays.equals(activeProfiles, new String[] {"e2e"})) {
      throw new IllegalStateException("E2E startup requires the e2e Spring profile only.");
    }
    if (expectedPort < 1 || expectedPort > 65535 || jdbcUrl == null
        || !jdbcUrl.startsWith(JDBC_PREFIX)) {
      throw new IllegalStateException("E2E datasource must be a valid PostgreSQL JDBC URL.");
    }

    try {
      URI uri = URI.create(jdbcUrl.substring(JDBC_PREFIX.length()));
      String database = uri.getPath() == null ? "" : uri.getPath().replaceFirst("^/", "");
      if (uri.getHost() == null || uri.getPort() != expectedPort
          || !REQUIRED_DATABASE.equals(database) || uri.getUserInfo() != null
          || uri.getFragment() != null || uri.getRawQuery() != null
          || !isLoopbackLiteral(uri.getHost())) {
        throw new IllegalStateException("E2E datasource must target loopback PostgreSQL port "
            + expectedPort + " and database " + REQUIRED_DATABASE + ".");
      }
    } catch (IllegalArgumentException exception) {
      throw new IllegalStateException("E2E datasource URL is malformed or unsafe.", exception);
    }
  }

  /** Accepts numeric loopback literals only, avoiding DNS lookups during safety validation. */
  private static boolean isLoopbackLiteral(String host) {
    if ("[::1]".equals(host) || "::1".equals(host)) {
      return true;
    }
    String[] octets = host.split("\\.");
    if (octets.length != 4 || !"127".equals(octets[0])) {
      return false;
    }
    return Arrays.stream(octets).allMatch(octet -> {
      try {
        int value = Integer.parseInt(octet);
        return value >= 0 && value <= 255;
      } catch (NumberFormatException exception) {
        return false;
      }
    });
  }
}
