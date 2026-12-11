package com.manager.events_api.infra.security;

import com.manager.events_api.infra.email.EmailSender;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "app.openapi.ui-enabled=false",
        "springdoc.swagger-ui.enabled=${app.openapi.ui-enabled:false}",
        "springdoc.api-docs.enabled=${app.openapi.ui-enabled:false}"
})
@AutoConfigureMockMvc
class OpenApiDisabledIntegrationTest {
    @Autowired MockMvc mockMvc;
    @MockitoBean EmailSender emailSender;

    @Test
    void swaggerUiAndApiDocsAreUnavailableWhenDisabled() throws Exception {
        mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isNotFound());
        mockMvc.perform(get("/v3/api-docs")).andExpect(status().isNotFound());
    }
}
