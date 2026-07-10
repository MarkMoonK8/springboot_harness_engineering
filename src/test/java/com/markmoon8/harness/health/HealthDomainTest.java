package com.markmoon8.harness.health;

import com.markmoon8.harness.health.adapter.in.web.HealthController;
import com.markmoon8.harness.health.application.port.in.HealthCheckUseCase;
import com.markmoon8.harness.health.application.service.HealthApplicationService;
import com.markmoon8.harness.health.domain.model.Health;
import com.markmoon8.harness.health.domain.model.HealthStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class HealthDomainTest {

    @Nested
    class DomainOwnsStatusDecision {

        @Test
        @DisplayName("REQ-204: Health 도메인이 상태 결정을 소유한다 — Health.up() 은 UP 상태의 불변 값 객체를 만든다")
        void healthDomainDecidesStatus() {
            Health health = Health.up();

            assertEquals(HealthStatus.UP, health.status());
            assertTrue(health.isUp());
            // 값 객체 — 같은 상태면 동등하다
            assertEquals(Health.up(), health);
        }

        @Test
        @DisplayName("REQ-204: HealthApplicationService 는 상태 결정을 도메인에 위임하고 도메인 타입(Health)을 반환한다")
        void applicationServiceDelegatesToDomain() {
            HealthApplicationService service = new HealthApplicationService();

            Health health = service.checkHealth();

            assertEquals(Health.up(), health);   // 도메인이 결정한 상태 그대로
        }
    }

    @Nested
    @WebMvcTest(HealthController.class)
    class AdapterConvertsDomainToResponse {

        @Autowired
        private MockMvc mockMvc;

        @MockitoBean
        private HealthCheckUseCase healthCheckUseCase;

        @Test
        @DisplayName("REQ-204: 웹 응답 status 는 도메인 Health 상태로부터 변환된다")
        void responseStatusConvertedFromDomain() throws Exception {
            Mockito.when(healthCheckUseCase.checkHealth()).thenReturn(Health.up());

            mockMvc.perform(get("/health"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value(HealthStatus.UP.name()));
        }
    }
}
