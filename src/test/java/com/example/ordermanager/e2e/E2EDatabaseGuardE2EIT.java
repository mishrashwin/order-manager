package com.example.ordermanager.e2e;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/** Verifies that the database guard accepts only the dedicated local E2E target. */
class E2EDatabaseGuardE2EIT {

  /** Accepts the configured loopback endpoint and exact E2E database name. */
  @Test
  void acceptsDedicatedLoopbackDatabase() {
    assertDoesNotThrow(() -> E2EDatabaseGuard.validate(
        "jdbc:postgresql://127.0.0.1:5432/order_manager_e2e", new String[] {"e2e"}, 5432));
  }

  /** Rejects remote database hosts before application context startup. */
  @Test
  void rejectsRemoteDatabaseHost() {
    assertThrows(IllegalStateException.class,
        () -> E2EDatabaseGuard.validate(
            "jdbc:postgresql://db.example.invalid:5432/order_manager_e2e", new String[] {"e2e"},
            5432));
  }

  /** Rejects development and unexpected database names before application context startup. */
  @Test
  void rejectsUnexpectedDatabaseName() {
    assertThrows(IllegalStateException.class,
        () -> E2EDatabaseGuard.validate(
            "jdbc:postgresql://127.0.0.1:5432/order_manager_analysis_v2", new String[] {"e2e"},
            5432));
  }

  /** Rejects an unexpected active Spring profile before application context startup. */
  @Test
  void rejectsUnexpectedSpringProfile() {
    assertThrows(IllegalStateException.class,
        () -> E2EDatabaseGuard.validate("jdbc:postgresql://127.0.0.1:5432/order_manager_e2e",
            new String[] {"dev"}, 5432));
  }

  /** Rejects an unexpected local PostgreSQL port. */
  @Test
  void rejectsUnexpectedPort() {
    assertThrows(IllegalStateException.class,
        () -> E2EDatabaseGuard.validate("jdbc:postgresql://127.0.0.1:5433/order_manager_e2e",
            new String[] {"e2e"}, 5432));
  }

  /** Rejects JDBC query properties that could alter the guarded connection target. */
  @Test
  void rejectsDatasourceQueryOverrides() {
    assertThrows(IllegalStateException.class,
        () -> E2EDatabaseGuard.validate(
            "jdbc:postgresql://127.0.0.1:5432/order_manager_e2e?host=db.example.invalid",
            new String[] {"e2e"}, 5432));
  }
}
