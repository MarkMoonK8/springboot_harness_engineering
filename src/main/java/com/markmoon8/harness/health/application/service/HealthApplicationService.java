package com.markmoon8.harness.health.application.service;

import com.markmoon8.harness.health.application.port.in.HealthCheckUseCase;
import com.markmoon8.harness.health.domain.model.Health;
import org.springframework.stereotype.Service;

/**
 * 헬스체크 유스케이스 조율 — 상태 결정은 도메인(Health)에 위임한다.
 */
@Service
public class HealthApplicationService implements HealthCheckUseCase {

    @Override
    public Health checkHealth() {
        return Health.up();
    }
}
