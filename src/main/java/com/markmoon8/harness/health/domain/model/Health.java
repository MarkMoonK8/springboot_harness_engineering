package com.markmoon8.harness.health.domain.model;

/**
 * 헬스체크 도메인 모델 — 상태 결정 로직을 소유하는 불변 값 객체.
 * 프레임워크 의존 없음 (순수 자바).
 */
public record Health(HealthStatus status) {

    /** 살아 있는 서비스의 상태를 결정한다. 상태 판단 규칙이 늘어나면 여기서 진화한다. */
    public static Health up() {
        return new Health(HealthStatus.UP);
    }

    public boolean isUp() {
        return status == HealthStatus.UP;
    }
}
