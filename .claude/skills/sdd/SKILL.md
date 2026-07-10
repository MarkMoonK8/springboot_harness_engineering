---
name: sdd
description: 새 기능/API/요구사항을 SDD(스펙 주도)로 개발하는 절차. 사용자가 새 기능, 엔드포인트, 요구사항 추가·변경을 요청하면 이 절차를 따른다.
---

# SDD 개발 절차

새 기능 요청을 받으면 아래 순서를 **반드시 이 순서대로** 진행한다.

## 1. 스펙 선언 (코드보다 먼저)

1. `spec/features/` 를 읽고 **다음 REQ 번호**를 정한다
   (feature 파일마다 백 단위 블록: account-lockout=1xx, health-ping=2xx, 다음 기능=3xx …).
2. 새 파일 `spec/features/<slug>-<임의 해시8자리>.yaml` 을 생성한다 (신규 생성은 허용됨):

```yaml
id: F-<해시8>
slug: <kebab-slug>
title: <한 줄 제목>
tier: A
owner: human            # 생성은 AI 초안, 이후 수정은 사람만
status: active

intent: >
  <왜 이 기능이 필요한지 1~3줄>

requirements:
  - id: REQ-<번호>
    ears: "WHEN <조건>, 시스템은 <행동> 한다."   # EARS 문법
    acceptance:
      - "<검증 가능한 인수 조건>"
```

3. **기존 스펙 파일은 절대 수정하지 않는다** (spec-guard 가 차단함).
   기존 요구사항 변경이 필요하면 사람에게 요청한다.

## 2. 구현 (헥사고날 — harness/rules 준수)

- 패키지: `com.markmoon8.harness.<feature>.{adapter,application,domain}`
- Controller 는 UseCase 인터페이스에만 의존 (Port 직접 호출 금지)
- Request 객체가 있으면 Mapper 로 Command 변환. `DTO` 명칭 금지.
- 비즈니스 로직은 도메인 객체 안에. 없으면 domain 계층 생략 가능 (ddd 룰).
- suffix: `UseCase` / `ApplicationService` / `Controller` / `Port` / `PersistenceAdapter`
  / `Request` / `Response` / `Command` / `Mapper`

## 3. 테스트 (REQ 연결)

- 각 REQ 마다 테스트 최소 1개, `@DisplayName("REQ-xxx: <요구사항 요약>")` 태그 필수.
- acceptance 항목이 실제로 검증되도록 작성한다 (태그만 달고 알맹이 없는 테스트 금지).

## 4. 게이트

- 턴을 끝내면 on-finish 훅이 rule-check 를 자동 실행한다. 별도 실행 불필요.
- RED 가 나오면 judge 근거(`harness/.cache/audit.log` 최신 항목)를 보고 고친 뒤 다시 끝낸다.
- 판정이 부당하다고 생각되면 룰(.md)을 임의로 고치지 말고 사람에게 보고한다.
