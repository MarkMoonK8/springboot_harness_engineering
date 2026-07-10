---
gate: block
context: spec/features src/test
votes: 1
---

스펙의 모든 요구사항이 테스트로 검증되어야 한다.

- 요구사항은 `spec/features` 의 `.yaml` 에서 `id: REQ-<숫자>` 형태로 '선언된' 것만 센다.
  (주석·설명 문장에 등장하는 `REQ-<숫자>` 는 요구사항이 아니므로 세지 않는다.)
- 선언된 각 요구사항 ID 가 `src/test` 아래 어딘가에서 최소 1번 참조되면 통과.
- 한 요구사항이라도 테스트에서 참조되지 않으면 실패(그 ID 를 밝힌다).
