package com.example.ordermanager.e2e;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpStatus;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

/** Replaces the application WebClient transport with a successful no-network E2E transport. */
@TestConfiguration(proxyBeanMethods = false)
public class E2ENetworkIsolationConfiguration {

  /** Supplies an HTTP client transport that never opens a network connection. */
  @Bean
  @Primary
  WebClient.Builder e2eWebClientBuilder() {
    return WebClient.builder()
        .exchangeFunction(request -> Mono.just(ClientResponse.create(HttpStatus.ACCEPTED)
            .header("Content-Type", "application/json").body("{}").build()));
  }
}
