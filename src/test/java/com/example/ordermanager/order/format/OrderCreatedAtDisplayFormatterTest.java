package com.example.ordermanager.order.format;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;

class OrderCreatedAtDisplayFormatterTest {

  private final OrderCreatedAtDisplayFormatter formatter =
      new OrderCreatedAtDisplayFormatter("Asia/Kolkata");

  /** Verifies an ordinary UTC instant is displayed five hours and thirty minutes later in IST. */
  @Test
  void format_convertsUtcInstantToIst() {
    assertThat(formatter.format(OffsetDateTime.parse("2026-07-02T10:15:00Z")))
        .isEqualTo("02 Jul 2026, 15:45 IST");
  }

  /** Verifies the configured zone conversion advances the displayed date across UTC midnight. */
  @Test
  void format_crossesMidnightUsingConfiguredZone() {
    assertThat(formatter.format(OffsetDateTime.parse("2026-01-31T20:45:00Z")))
        .isEqualTo("01 Feb 2026, 02:15 IST");
  }

  /** Verifies legacy orders without a creation timestamp use the agreed em dash fallback. */
  @Test
  void format_nullTimestampReturnsEmDash() {
    assertThat(formatter.format(null)).isEqualTo("—");
  }
}
