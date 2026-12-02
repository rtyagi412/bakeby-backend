package com.bakeby.bakebybackend.common.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bakeby.bakebybackend.common.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@WebMvcTest
@Import({SecurityConfig.class, RestAuthenticationEntryPoint.class, GlobalExceptionHandler.class})
class SecurityConfigTest {

  @Autowired private MockMvc mockMvc;

  @Test
  @DisplayName("C-5 / R-1: unknown route without a token is 401 UNAUTHENTICATED ErrorDetails")
  void unknownRouteWithoutTokenIs401ErrorDetails() throws Exception {
    MvcResult result =
        mockMvc
            .perform(get("/api/v1/anything"))
            .andExpect(status().isUnauthorized())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.status").value(401))
            .andExpect(jsonPath("$.title").value("Unauthorized"))
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
            .andExpect(jsonPath("$.detail").value("Authentication is required."))
            .andExpect(jsonPath("$.errors").doesNotExist())
            .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE))
            .andReturn();

    assertThat(result.getResponse().getHeaders(HttpHeaders.WWW_AUTHENTICATE))
        .noneMatch(value -> value.toLowerCase().contains("basic"));
    assertThat(result.getResponse().getCookie("JSESSIONID")).isNull();
    assertThat(result.getRequest().getSession(false)).isNull();
  }

  @Test
  @DisplayName("C-5: a non-GET call to the public stores path still needs a token")
  void postToStoresWithoutTokenIs401() throws Exception {
    mockMvc
        .perform(post("/api/v1/stores"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
  }

  @Test
  @DisplayName("C-5: GET /api/v1/stores is on the public allow-list (404 until B3 adds the route)")
  void publicStoresRouteIsNotBlockedWithoutToken() throws Exception {
    mockMvc.perform(get("/api/v1/stores")).andExpect(status().isNotFound());
  }
}
