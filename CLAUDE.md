# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Build & Development Commands

### Build
```bash
./gradlew build
```

### Run Tests
```bash
./gradlew test
```

### Running Specific Tests
```bash
./gradlew test --tests "com.markmoon8.harness.account.AccountServiceTest"
./gradlew test --tests "com.markmoon8.harness.health.*"   # whole package
```

### Run Locally
```bash
./gradlew bootRun
# Jetty (Tomcat 제외), port 8080
```

### 게이트 수동 실행 (즉시 확인용 — 평소엔 자동)
```bash
bash harness/rule-check.sh          # 룰 전체 판정 (LLM judge + 캐시)
tail -20 harness/.cache/audit.log   # 최근 판정 근거 확인
```

## Technology Stack

- **Java**: 21
- **Spring Boot**: 4.1.0 (spring-boot-starter-web + Jetty, Tomcat 제외)
- **Test**: JUnit, MockMvc (starter-test + starter-webmvc-test — Boot 4 는 MockMvc 슬라이스 모듈 분리)
- **Harness**: bash + claude CLI (LLM-as-judge 게이트)

## Development Workflow — SDD (최상위 원칙)

**모든 기능 구현은 SDD(Spec-Driven Development) 워크플로우를 따른다.**

"개발해줘", "구현해줘", "추가해줘", "수정해줘" 등 코드 변경을 수반하는 요청이 오면,
바로 구현하지 말고 반드시 `sdd` 스킬을 먼저 호출하여 다음 순서로 진행한다:

1. **Clarify** — 요구사항 명확화
2. **Spec** — `spec/features/<slug>-<해시8>.yaml` 에 요구사항 선언 (REQ-xxx, EARS 문법)
3. **Implement** — 헥사고날 구조로 구현 (아래 Architecture + Rules 준수)
4. **Test** — 각 REQ 를 `@DisplayName("REQ-xxx: ...")` 태그 테스트로 검증
5. **Gate** — 턴 종료 시 on-finish 훅이 rule-check 를 자동 실행. GREEN 이어야 완료.

단, 오타 수정, 단순 리네이밍 등 명백히 trivial 한 변경은 예외로 한다.

### 스펙 소유권 (spec-guard 가 강제)
- 신규 스펙 **생성 = AI 허용** (사람이 검토). 사람이 말한 의도를 EARS/REQ 로 정형화한다.
- 기존 스펙 **수정 = 사람만**. AI 가 코드에 맞춰 의도를 바꾸는 것을 훅이 차단한다. 우회 금지.
- **완료는 선언이 아니라 획득이다** — 게이트 GREEN 만이 완료다.

## Architecture

This project follows **Hexagonal Architecture (Ports & Adapters)** pattern.

### Layer Structure

**Package-by-feature**: 루트에는 ① **도메인(feature) 모듈**과 ② **공통(cross-cutting) 패키지**가 있다.
레이어 폴더(`domain/`, `application/`, `adapter/`, `infrastructure/`)는 *각 feature 모듈 안에* 둔다.

```
src/main/java/com/markmoon8/harness/
├── {feature}/                # Feature 모듈 — 내부에 헥사고날 레이어 전체
│   ├── domain/               #   순수 비즈니스 (프레임워크 의존 0)
│   │   ├── model/            #     도메인 모델 (불변/값 객체 지향)
│   │   ├── service/          #     Domain Service (꼭 필요할 때만 — ddd 룰)
│   │   └── port/out/         #     Out Port 인터페이스 (모든 out port 는 여기)
│   ├── application/          #   유스케이스 조율
│   │   ├── port/in/          #     UseCase 인터페이스 (인바운드 포트)
│   │   ├── service/          #     ApplicationService (UseCase 구현)
│   │   └── mapper/           #     Request↔Command↔Domain 변환
│   ├── adapter/
│   │   ├── in/web/           #     Controller + Request/Response 객체
│   │   └── out/{persistence,rest}/  # Out Port 구현 + 외부호출용 Request/Response
│   └── infrastructure/       #   기술 세부 (JPA Entity/Repository 등 — 도입 시)
│
├── common/                   # Cross-cutting: annotation, exception, api/response 등
├── config/                   # 전역 Spring 설정
└── adapter/                  # 전역 인터셉터, 예외 핸들러, HealthCheckController
```

> 새 클래스는 도메인에 속하면 해당 `{feature}/` 모듈에, 어디에도 안 속하면 공통 패키지에.
> 새 도메인이면 새 `{feature}/` 모듈을 만든다.

### Ports & Adapters Flow

```
Controller (adapter/in/web)
  → UseCase (application/port/in)
  → ApplicationService (implements UseCase)
  → [optional] DomainService (복잡한 비즈니스 로직)
  → Out Port (domain/port/out — 모든 out port 는 여기)
  → PersistenceAdapter / RestAdapter (implements the Out Port)
```

### 입력/출력 모델 흐름 (arch-check 룰이 강제)

- **인바운드**: `Request(adapter) → [Mapper] → Command(application) → 도메인 타입(domain)`
  Request 는 adapter 소유 — application/domain 유입 금지. Command 는 domain 유입 금지.
- **아웃바운드(MSA 타 도메인 호출 등)**: Port 시그니처는 도메인 언어만.
  외부 호출용 Request/Response 는 adapter/out 소유, 변환(Mapper)도 어댑터 책임.

### Naming Conventions (code-style 룰이 강제)

- **Domain Models**: 단순 도메인명 (e.g., `Member`, `Account`)
- **JPA Entity**: `Entity` suffix + `@Table(name = "...")` 필수 (도입 시)
- **Repository**: `Repository` suffix
- **Out Port**: `Port` suffix, `domain/port/out/` 에 위치
- **Persistence/REST Adapter**: `PersistenceAdapter` / `Adapter` suffix
- **Use Case**: `UseCase` suffix
- **Application Service**: `ApplicationService` suffix
- **Mapper**: `Mapper` suffix
- **웹 요청/응답**: `Request` / `Response` suffix — **`DTO` 명칭 금지**
- **UseCase 입력 모델**: `Command` suffix
- 메서드/프로퍼티에 언더바 금지 (단, `static final` 상수는 UPPER_SNAKE_CASE 허용)

### Optional vs Null
- **Out Port**: nullable 반환 (`null` if not found) — 도메인이 `Optional` 에 의존하지 않게
- **JPA Repository**: `Optional` 허용 (도입 시) — Adapter 가 `.orElse(null)` 로 unwrap

### 트랜잭션 (RDB/JPA 도입 시에만 적용)
- 읽기: `@ReadOnly` + `@Transactional(readOnly = true)` / 쓰기: `@Transactional`
- 기본은 ApplicationService 에서 경계 설정. 단 **외부세계 I/O 를 오케스트레이션하는
  ApplicationService 에는 트랜잭션 금지** — DB 작업만 하는 하위 단위에 건다.
  상세: `harness/rules/code-style.md`

## Testing

- 각 REQ 는 `@DisplayName("REQ-xxx: ...")` 테스트로 최소 1번 검증 (spec-has-tests 룰이 강제).
- 엔드포인트 인수조건(HTTP 상태/응답)은 MockMvc 로 실제 검증한다. 태그만 달고
  알맹이 없는 테스트 금지.

## Harness (게이트 시스템)

- `harness/rules/*.md` — 자연어 룰. LLM(claude) 이 판정. **룰 추가 = .md 한 장.**
- `harness/rule-check.sh` — 판정 오케스트레이터. 판정 캐시로 변경된 룰/코드만 LLM 호출.
- `harness/spec-guard.sh` — 기존 스펙 수정 차단 (신규 생성은 허용).
- `harness/on-finish.sh` — 턴 종료 시 자동 게이트. RED 면 완료 불가.
  마지막 GREEN 이후 게이트 대상(src/spec/룰/빌드)이 안 바뀐 턴(분석·질문 등)은 판정 없이 통과.
  RED 반려는 턴당 최대 3회(`HARNESS_MAX_BOUNCES` 로 조정) — 소진 시 통과되지만 RED 로 기록된다.
- `harness/.cache/audit.log` — 판정 감사 로그 (로컬 개발용). RED 원인은 여기서 확인.
- **주의**: 판정용 하위 claude 호출은 반드시 프로젝트 밖(temp dir)에서 — 훅 재귀 방지.
- 판정이 부당하다고 판단되면 룰(.md)을 임의로 고치지 말고 사람에게 보고한다.

## Rules
- Architecture: @harness/rules/arch-check.md
- DDD: @harness/rules/ddd.md
- Code Style: @harness/rules/code-style.md
- Spec↔Test: @harness/rules/spec-has-tests.md
