package com.example.ordermanager.order.format;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Formats order creation instants for the Orders table in its configured display timezone. */
@Component
public class OrderCreatedAtDisplayFormatter {

  private static final DateTimeFormatter DISPLAY_FORMATTER =
      DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm 'IST'", Locale.ENGLISH);

  private final ZoneId displayZone;

  /** Builds the formatter with the centrally configured order timestamp display timezone. */
  public OrderCreatedAtDisplayFormatter(@Value("${app.display.time-zone}") String displayTimeZone) {
    this.displayZone = ZoneId.of(displayTimeZone);
  }

  /** Formats the original creation instant in the configured display zone, or an em dash for NULL. */
  public String format(OffsetDateTime createdAt) {
    if (createdAt == null) {
      return "—";
    }
    return createdAt.atZoneSameInstant(displayZone).format(DISPLAY_FORMATTER);
  }
}
