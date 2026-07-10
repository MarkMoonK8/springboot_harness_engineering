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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class HealthPingFlowTest {

    @Nested
    @WebMvcTest(HealthController.class)
    class ControllerDelegatesToUseCase {

        @Autowired
        private MockMvc mockMvc;

        @MockitoBean
        private HealthCheckUseCase healthCheckUseCase;

        @Test
        @DisplayName("REQ-203: Controller 는 HealthCheckUseCase 에 위임하고, 포트가 반환한 상태가 그대로 응답 status 가 된다")
        void controllerDelegatesToUseCasePort() throws Exception {
            // 슬라이스 컨텍스트에는 구현체(ApplicationService)가 없다 — 컨트롤러가
            // 인터페이스에만 의존해야 이 테스트가 성립한다. UP 이 아닌 상태(DOWN)를
            // 포트가 반환하게 해서, 응답이 하드코딩이 아니라 위임 결과임을 증명한다.
            Mockito.when(healthCheckUseCase.checkHealth()).thenReturn(new Health(HealthStatus.DOWN));

            mockMvc.perform(get("/health"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("DOWN"));

            Mockito.verify(healthCheckUseCase).checkHealth();
        }
    }

    @Nested
    class ApplicationServiceDecidesStatus {

        @Test
        @DisplayName("REQ-203: HealthApplicationService 가 HealthCheckUseCase 를 구현하고 UP 상태를 반환한다")
        void applicationServiceImplementsUseCaseAndReturnsUp() {
            HealthApplicationService service = new HealthApplicationService();

            assertInstanceOf(HealthCheckUseCase.class, service);
            assertEquals(Health.up(), service.checkHealth());
        }
    }
}
