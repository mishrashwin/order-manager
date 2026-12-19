package com.example.ordermanager.config;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Provides a lightweight check that an authenticated browser session still exists. */
@RestController
public class SessionHeartbeatController {

  /** Returns no content only when this request is backed by an existing servlet session. */
  @GetMapping("/session/heartbeat")
  public ResponseEntity<Void> heartbeat(HttpServletRequest request) {
    if (request.getSession(false) == null) {
      return ResponseEntity.status(401).cacheControl(CacheControl.noStore())
          .header(HttpHeaders.PRAGMA, "no-cache").build();
    }
    return ResponseEntity.noContent().cacheControl(CacheControl.noStore())
        .header(HttpHeaders.PRAGMA, "no-cache").build();
  }
}
