package dev.jsamuelap.oikonomiaapi.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.jsamuelap.oikonomiaapi.user.infrastructure.in.rest.LoginResponse;

public abstract class ApiFlowTestSupport extends IntegrationTestSupport {
  protected static final String PASSWORD = "Password123#";
  protected static final String ORIGIN = "http://localhost:4200";

  @Autowired
  protected RestTestClient client;

  protected void signup(String email) {
    client.post().uri("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON)
      .body(Map.of("firstName", "Sam", "lastName", "Aldana", "email", email, "password", PASSWORD)).exchange()
      .expectStatus().isCreated();
  }

  protected String signupAndLogin(String email) {
    signup(email);
    return client.post().uri("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
      .body(Map.of("email", email, "password", PASSWORD)).exchange().expectStatus().isOk()
      .expectBody(LoginResponse.class).returnResult().getResponseBody().accessToken();
  }

  protected UUID createCategory(String accessToken, String name, String flowType) {
    String location = client.post().uri("/api/v1/categories").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
      .contentType(MediaType.APPLICATION_JSON).body(Map.of("name", name, "flowType", flowType)).exchange()
      .expectStatus().isCreated().returnResult().getResponseHeaders().getLocation().getPath();
    return UUID.fromString(location.substring(location.lastIndexOf('/') + 1));
  }

  protected RestTestClient.ResponseSpec postFromAllowedOrigin(String accessToken, String uri, Map<String, ?> body) {
    return client.post().uri(uri).header(HttpHeaders.ORIGIN, ORIGIN)
      .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken).contentType(MediaType.APPLICATION_JSON).body(body)
      .exchange();
  }

  protected void assertExposedLocation(RestTestClient.ResponseSpec response, String locationPrefix) {
    response.expectStatus().isCreated().expectHeader()
      .value(HttpHeaders.LOCATION, location -> assertThat(location).startsWith(locationPrefix)).expectHeader()
      .value(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, exposed -> assertThat(exposed).contains(HttpHeaders.LOCATION));
  }

  protected void assertLocationDocumented(String path) {
    client.get().uri("/api-docs").exchange().expectStatus().isOk().expectBody()
      .jsonPath("$.paths['%s'].post.responses['201'].headers.Location".formatted(path)).exists();
  }
}
