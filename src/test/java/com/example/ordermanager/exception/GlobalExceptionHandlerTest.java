package com.example.ordermanager.exception;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

class GlobalExceptionHandlerTest {

  private final ObjectMapper objectMapper = new ObjectMapper();

  /** Redirects PO update persistence failures to the form with safe user-facing feedback. */
  @Test
  void dataIntegrityFailureForPoUpdateRedirectsToEditForm() {
    GlobalExceptionHandler handler = new GlobalExceptionHandler();
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setServletPath("/vendor/pos/update/4");
    RedirectAttributesModelMap attributes = new RedirectAttributesModelMap();

    Object result = handler.handleDataIntegrityViolation(
        new DataIntegrityViolationException("private SQL constraint detail"), request, attributes);

    assertThat(result).isEqualTo("redirect:/vendor/pos/4/edit");
    assertThat(attributes.getFlashAttributes()).containsKey("poError");
    assertThat(attributes.getFlashAttributes().get("poError").toString())
        .doesNotContain("private SQL constraint detail");
  }

  /** Uses a fixed generic response for unexpected errors instead of reflecting exception text. */
  @Test
  void genericFailureSerializesSafeJsonWithoutExposingExceptionOrRequestPath() throws Exception {
    GlobalExceptionHandler handler = new GlobalExceptionHandler();

    ResponseEntity<Object> response =
        handler.handleGeneric(new IllegalStateException("private SQL and schema details"), null);

    assertThat(response.getStatusCode().value()).isEqualTo(500);
    assertThat(response.getBody()).isNotNull();

    String serialized = objectMapper.writeValueAsString(response.getBody());
    JsonNode json = objectMapper.readTree(serialized);
    assertThat(json.get("timestamp").isTextual()).isTrue();
    assertThat(Instant.parse(json.get("timestamp").asText())).isNotNull();
    assertThat(json.get("status").asInt()).isEqualTo(500);
    assertThat(json.get("error").asText()).isEqualTo("Internal Server Error");
    assertThat(json.get("message").asText()).isEqualTo(
        "An error occurred while processing your request. Please contact support if the issue persists.");
    assertThat(json.has("path")).isFalse();
    assertThat(serialized).doesNotContain("private SQL", "schema details", "IllegalStateException",
        "stackTrace", "cause");
  }
}
