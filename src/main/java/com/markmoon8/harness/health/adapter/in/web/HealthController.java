package com.markmoon8.harness.health.adapter.in.web;

import com.markmoon8.harness.health.adapter.in.web.response.HealthResponse;
import com.markmoon8.harness.health.application.port.in.HealthCheckUseCase;
import com.markmoon8.harness.health.domain.model.Health;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {

    private final HealthCheckUseCase healthCheckUseCase;

    public HealthController(HealthCheckUseCase healthCheckUseCase) {
        this.healthCheckUseCase = healthCheckUseCase;
    }

    @GetMapping("/health")
    public HealthResponse health() {
        Health health = healthCheckUseCase.checkHealth();
        return new HealthResponse(health.status().name());   // 도메인 → 웹 응답 변환은 adapter 책임
    }
}
