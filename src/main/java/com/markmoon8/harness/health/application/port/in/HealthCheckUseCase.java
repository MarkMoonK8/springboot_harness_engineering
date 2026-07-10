package com.markmoon8.harness.health.application.port.in;

import com.markmoon8.harness.health.domain.model.Health;

/**
 * 인바운드 포트 — 서비스 생존 확인. 도메인 언어(Health)로만 응답한다.
 */
public interface HealthCheckUseCase {

    /** 현재 서비스 상태를 반환한다. */
    Health checkHealth();
}
