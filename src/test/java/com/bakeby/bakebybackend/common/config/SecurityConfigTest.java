package com.bakeby.bakebybackend.common.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bakeby.bakebybackend.catalog.dto.StoreQuery;
import com.bakeby.bakebybackend.catalog.dto.StoreResponse;
import com.bakeby.bakebybackend.catalog.service.StoreService;
import com.bakeby.bakebybackend.common.exception.GlobalExceptionHandler;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@WebMvcTest
@Import({SecurityConfig.class, RestAuthenticationEntryPoint.class, GlobalExceptionHandler.class})
class SecurityConfigTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private StoreService storeService;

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
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
        .andExpect(jsonPath("$.status").value(401))
        .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
        .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
  }

  @Test
  @DisplayName("C-5 / AC-12: GET /api/v1/stores is on the public allow-list and returns 200")
  void publicStoresRouteIsNotBlockedWithoutToken() throws Exception {
    given(storeService.listStores(any(StoreQuery.class)))
        .willReturn(new PageImpl<StoreResponse>(List.of(), PageRequest.of(0, 20), 0));

    mockMvc
        .perform(get("/api/v1/stores"))
        .andExpect(status().isOk())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
        .andExpect(jsonPath("$.code").doesNotExist())
        .andExpect(jsonPath("$.data").isEmpty())
        .andExpect(header().doesNotExist(HttpHeaders.WWW_AUTHENTICATE));
  }
}
