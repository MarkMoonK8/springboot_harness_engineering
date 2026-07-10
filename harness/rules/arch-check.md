---
gate: block
context: src/main/java
votes: 1
---
# Hexagonal Architecture Rules

## 레이어 의존성 방향

```
[Controller] → [UseCase] → [ApplicationService] → [DomainService] → [Port] → [PersistenceAdapter] → [Repository]
```

- 화살표 방향으로만 의존 가능
- 역방향 의존은 절대 금지

## 레이어별 책임

### Domain Layer (`domain/`)
- 순수 비즈니스 로직만 포함
- JPA 등 프레임워크 의존성 없음
- Model: 불변 또는 값 객체
- Service: 여러 저장소를 조합하는 복잡한 비즈니스 로직
- Port (out): Port 인터페이스 — 구현체 모름

### Application Layer (`application/`)
- Use Case 조율 (오케스트레이션)
- 트랜잭션 경계 설정
- Domain Service 또는 Port 직접 호출
- DTO ↔ Domain 변환은 Mapper 사용

### Adapter Layer (`adapter/`)
- in/web: HTTP 요청 수신, 응답 반환
- out/persistence: Port 인터페이스 구현, Entity ↔ Domain 변환
- out/rest: 외부 API 호출

### Infrastructure Layer (`infrastructure/`)
- Spring 설정, JPA Entity, Repository
- 기술 세부사항 캡슐화

## 입력 모델 흐름 — Request → Command → Domain

각 레이어는 자기 입력 모델만 사용한다. 흐름: `Request(adapter) → [Mapper] → Command(application) → 도메인 타입/원시값(domain)`

- **Request/Response DTO 는 adapter 소유.** application·domain 에서 import/참조 금지.
- Request 객체를 받는 엔드포인트는 **Mapper 로 Command 로 변환**해서 UseCase 에 넘긴다.
  Controller 가 Request 를 그대로 UseCase 에 전달하면 위반.
- **Command 는 application 소유.** domain 으로 가면 안 된다 — 도메인 메서드는
  도메인 타입/원시값만 받는다. (파라미터가 한두 개라 Request/Command 객체 자체가
  없는 단순 엔드포인트는 원시값 전달 허용)

```java
// 금지: application 이 웹 Request 를 직접 받음
public interface RegisterMemberUseCase {
    void register(MemberRegisterRequest request);   // ❌ adapter DTO 유입
    void register(RegisterMemberCommand command);   // ✅ application 소유 Command
}

// 금지: domain 이 Command 를 참조
public class Member {
    public static Member from(RegisterMemberCommand command) { ... }  // ❌
    public static Member of(String name, String email) { ... }        // ✅ 도메인 언어만
}

// Controller — Mapper 로 변환 후 전달
RegisterMemberCommand command = memberWebMapper.toCommand(request);   // ✅
registerMemberUseCase.register(command);
```

## 출력 모델 흐름 — 외부 세계 호출 (MSA 타 도메인, 외부 API)

인바운드와 대칭이다. 흐름: `application(Port, 도메인 언어) → [adapter Mapper] → 외부도메인 Request → HTTP`

- application 이 외부 세계를 호출할 때는 **out Port 를 통해서만** 한다.
- **Port 시그니처는 도메인 언어(도메인 타입/원시값)만 사용.** 외부 API 의
  Request/Response 객체가 Port 시그니처에 나타나면 위반.
- **외부 호출용 Request/Response 객체는 adapter(out/rest) 소유.** 그 도메인 호출 전용
  Request 객체를 adapter 계층에 만들고, 도메인 모델 ↔ 외부 Request/Response 변환(Mapper)은
  어댑터가 담당한다. application·domain 에서 이 객체들을 import 하면 위반.

```java
// out Port (application 소유) — 도메인 언어만
public interface PaymentPort {
    PaymentResult pay(Order order);                    // ✅
    PaymentApiResponse pay(PaymentApiRequest request); // ❌ 외부 wire 모델이 포트에 유입
}

// adapter/out/rest — 외부 도메인용 Request/Response 는 여기 소유
public class PaymentRestAdapter implements PaymentPort {
    public PaymentResult pay(Order order) {
        PaymentRequest request = paymentMapper.toRequest(order);   // ✅ 변환은 어댑터에서
        PaymentResponse response = paymentClient.pay(request);
        return paymentMapper.toDomain(response);
    }
}
```

## 금지 사항

```java
// 금지: Domain에서 Entity import
import com.markmoon8.harness.infrastructure.persistence.entity.MemberEntity;

// 금지: Controller에서 Port 직접 호출
@RestController
class SomeController {
    private final SomePort port; // ❌
    private final SomeUseCase useCase; // ✅
}

// 금지: Application Service에서 Entity 사용
class SomeApplicationService {
    public void execute() {
        SomeEntity entity = ...; // ❌
        Some domain = mapper.toDomain(entity); // ✅
    }
}
```