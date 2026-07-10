---
gate: block
context: src/main/java
votes: 1
---

# Code Style Rules

## 네이밍 — 언더바 사용 금지

** 메서드명, 프로퍼티명 모두 언더바(_)를 절대 사용하지 않는다.**
단, `static final` 상수는 자바 관례대로 UPPER_SNAKE_CASE 를 허용한다.

```java
// 메서드명
public void findByMemberId() {}  // ✅
public void find_by_member_id()  // ❌

// 프로퍼티명
private String siteId;   // ✅
private String site_id;  // ❌

// 상수 (예외)
private static final int MAX_FAILURES = 5;  // ✅ UPPER_SNAKE_CASE 허용
```

## 클래스 네이밍 컨벤션

| 종류 | 규칙 | 예시                                        |
|------|------|-------------------------------------------|
| Domain Model | 단순 도메인명 | `Member`, `User`                          |
| JPA Entity | `Entity` suffix | `MemberEntity`, `UserEntity`              |
| JPA Repository | `Repository` suffix | `MemberRepository`                        |
| Out Port | `Port` suffix | `MetricsQueryPort`, `LicenseLogQueryPort` |
| Persistence Adapter | `PersistenceAdapter` suffix | `MemberPersistenceAdapter`                |
| Use Case | `UseCase` suffix | `AuthenticationUseCase`                   |
| Application Service | `ApplicationService` suffix | `AuthenticationApplicationService`        |
| MapStruct Mapper | `Mapper` suffix | `MemberMapper`                            |
| REST Controller | `Controller` suffix | `SiteLicenseCipherKeyController`          |
| 웹 요청/응답 객체 | `Request` / `Response` suffix | `UserRequest`, `LoginResponse`            |
| 외부 호출 요청/응답 객체 | `<대상>Request` / `<대상>Response` suffix | `PaymentRequest`, `MemberQueryResponse`   |
| UseCase 입력 모델 | `Command` suffix | `RegisterMemberCommand`                   |

**`DTO` 라는 명칭(접미사)은 금지한다.** 역할이 드러나는 이름을 쓴다.

```java
public class UserDTO { }        // ❌ DTO 접미사 금지
public class UserRequest { }    // ✅ 역할(요청)이 이름에 드러남
public class UserResponse { }   // ✅
```

## 반환 타입

- **Out Port 인터페이스**: nullable 타입 반환 (`null` if not found) — 도메인이 `Optional` 같은 외부 타입에 의존하지 않도록
- **JPA Repository**: Spring Data JPA 관례 따라 `Optional<T>` 허용
- **PersistenceAdapter**: Repository의 `Optional`을 `.orElse(null)`로 unwrap해서 Port 계약 준수

```java
// Out Port 인터페이스 ✅
Member findByUserId(String userId); // returns null if not found

// JPA Repository ✅
Optional<Member> findByUserId(String userId); // Spring Data JPA 관례

// PersistenceAdapter ✅
public Member findByUserId(String userId) {
    return repository.findByUserId(userId).orElse(null);
}
```

## 트랜잭션

**적용 조건: RDB 영속성(JPA/JDBC)이 있는 경우에만 적용한다.**
(Redis/NoSQL/외부 API 만 쓰는 서비스에는 트랜잭션 애노테이션을 요구하지 않는다.)

- 읽기: `@ReadOnly` + `@Transactional(readOnly = true)` 함께 사용
- 쓰기: `@Transactional`
- 기본: Application Service 에서 트랜잭션 경계 설정 (Persistence Adapter 에서는 보조적으로만)

**예외 — 외부세계 호출이 섞인 유스케이스:**
Application Service 가 외부세계 I/O(REST 호출, 메시지 발행 등 Out Port Blocking I/O)를
오케스트레이션하는 경우, Application Service 에 `@Transactional` 을 걸면 안 된다.

- 이유 1: 외부 응답을 기다리는 동안 DB 커넥션/트랜잭션을 점유 → 롱 트랜잭션, 커넥션 풀 고갈
- 이유 2: 외부 호출은 롤백 불가 — DB 는 롤백돼도 이미 나간 호출은 못 되돌림 → 정합성 깨짐
- 대신: 트랜잭션은 **DB 작업만 하는 하위 단위**(Domain Service, Persistence Adapter 등)에 걸고,
  외부 호출은 트랜잭션 밖에서 수행한다. (원자성이 꼭 필요하면 outbox 패턴 사용)