# springboot-harness — LLM-as-Judge Harness Engineering Sample

> AI 에이전트가 "다 했습니다"라고 **선언**하는 것과, 실제로 **다 된 것**은 다르다.
> 이 저장소는 그 간극을 메우는 **LLM-as-judge 기반 harness 엔지니어링**의 최소 작동 샘플이다.

*(English version below — [Jump to English](#english))*

---

## 왜 만들었나 — SDD 의 한계

SDD(Spec-Driven Development)는 방향을 준다: 요구사항을 스펙(EARS/REQ)으로 먼저 선언하고, 구현과 테스트를 스펙에 연결한다. 그러나 **SDD 는 선언일 뿐, 스스로를 강제하지 못한다.** AI 에이전트와 일해보면 세 가지 구멍이 반복된다:

1. **조기 완료 선언** — 스펙을 다 충족하지 않았는데 "완료했습니다"라고 말한다.
2. **골대 옮기기** — 코드를 스펙에 맞추는 대신, 스펙을 코드에 맞춰 고친다.
3. **컴파일되지 않는 규칙의 침식** — 헥사고날 의존 방향, DDD 원칙, 네이밍 컨벤션 같은 규칙은 컴파일러가 못 잡는다. 조금씩 어겨도 빌드는 초록불이다.

이 저장소의 harness 는 그 세 구멍을 각각 막는 장치다:

| SDD 의 구멍 | Harness 장치 |
|---|---|
| 조기 완료 선언 | **끝내기 검문소** — AI 가 작업을 마치려는 순간 규칙 검사가 자동 실행되고, 전부 통과(GREEN)해야만 "완료"가 인정된다. *완료는 선언이 아니라 획득이다.* |
| 골대 옮기기 | **스펙 잠금** — 새 스펙 작성은 AI 도 할 수 있지만(사람이 검토), 이미 선언된 스펙을 고치는 것은 사람만 가능하다. AI 가 고치려 들면 그 자리에서 거부된다. |
| 컴파일 안 되는 규칙 | **AI 심판** — 규칙을 마크다운에 자연어로 적어두면, 별도의 AI 가 코드를 읽고 지켜졌는지 PASS/FAIL 로 판정한다. |

구현 재료는 Claude Code 의 **훅(hook)** 두 개가 전부다. 훅이란 "정해진 순간에 자동 실행되는 스크립트"인데, 여기서는 ① AI 가 파일을 고치기 직전(`PreToolUse` → 스펙 잠금), ② AI 가 작업을 마치려는 직전(`Stop` → 끝내기 검문소)에 걸어뒀다.

## 아키텍처

```
AI 가 작업을 마치려는 순간 (Stop 훅)
   │
   ▼
on-finish.sh ──(마지막 GREEN 이후 안 바뀜?)──▶ 검사 없이 통과 (분석·질문만 한 경우)
   │ 뭔가 바뀜
   ▼
rule-check.sh
   ├─ harness/rules/*.md  → AI 심판 판정 (지난 판정 캐시가 있으면 AI 호출 0회)
   ├─ harness/rules/*.sh  → 그대로 실행 (예: gradle test)
   ▼
GREEN → 완료 인정
RED   → 반려 + 뭘 고쳐야 하는지 제시 (턴당 최대 N회 — 기본 3, HARNESS_MAX_BOUNCES 로 조정.
        한도 소진 시 무한 루프 방지를 위해 통과시키되 RED 로 기록)

AI 가 파일을 고치려는 순간 (PreToolUse 훅)
   │
   ▼
spec-guard.sh ── spec/features/ 의 기존 파일이면 거부, 새 파일 작성이면 허용
```

**구성 요소** (bash ~180줄이 전부):

- `harness/rules/*.md` — 자연어 룰. **룰 추가 = .md 한 장.** frontmatter 로 판정 방식 제어:
  ```yaml
  ---
  gate: block              # block=RED 시 완료 차단 / advisory=경고만
  context: src/main/java   # 판정에 넣을 코드 범위 (공백 구분 다중 경로)
  votes: 1                 # N 회 판정 다수결 (비결정성 완화)
  ---
  ```
- `harness/rule-check.sh` — 판정 오케스트레이터. **판정 캐시**: (룰+컨텍스트 코드) 해시가 같으면 지난 판정 재사용 → LLM 비용이 변경량에 비례. 해시별 누적이라 A→B→A 편집도 캐시 히트.
- `harness/spec-guard.sh` — 스펙 잠금. 스펙 소유권 비대칭(생성=AI, 수정=사람)을 강제한다.
- `harness/on-finish.sh` — 끝내기 검문소. 마지막 GREEN 이후 아무것도 안 바뀐 작업은 그냥 통과시키고, 뭔가 만든 작업만 검사한다. RED 면 턴당 최대 N회 반려한다 (기본 3, `HARNESS_MAX_BOUNCES` 환경변수로 조정).
- `harness/.cache/audit.log` — append-only 감사 로그. 모든 판정의 시각·근거·judge 응답 전문이 남는다.

## 퀵스타트

요구사항: JDK 21+, [Claude Code](https://claude.com/claude-code) CLI (`claude` 명령이 judge 로 쓰인다).

```bash
git clone <this-repo> && cd <this-repo>
./gradlew test                      # 샘플 앱 테스트
bash harness/rule-check.sh          # 규칙 검사 수동 실행 (첫 실행은 AI 판정, 이후 캐시)
tail -30 harness/.cache/audit.log   # 판정 근거 확인
```

Claude Code 로 이 디렉토리를 열면 `.claude/settings.json` 의 훅이 자동 활성화된다. 이후 AI 에게 기능을 요청하면 SDD 스킬(`.claude/skills/sdd/`)이 스펙 선언 → 구현 → REQ 태그 테스트 → 게이트 순서를 강제한다.

샘플 앱은 의도적으로 작다: 헥사고날 구조의 `/health` 엔드포인트 하나 (Controller → UseCase 포트 → ApplicationService → 도메인 모델 `Health`). 스펙은 `spec/features/health-1ac61c13.yaml` 의 REQ-201~204.

## 실전 기록 — 이 harness 가 실제로 작동한 순간들

이 저장소를 만드는 세션에서 실제로 벌어진 일들이다:

- **빈 프로젝트에서 검문소가 RED** — AI 심판이 "판정할 코드가 없으니 보수적으로 FAIL" 을 선언, 완료가 거부됐다. 코드가 생기고 테스트가 통과하자 GREEN 을 **획득**했다.
- **AI 의 기존 스펙 수정 시도를 스펙 잠금이 거부** — 사람이 요청했더라도 AI 의 파일 수정 도구는 막힌다. 결국 신규 보강 스펙 작성(허용된 경로)으로 우회 없이 해결했고, 병합은 사람 지시로만 진행됐다.
- **AI 심판의 비결정성 실증** — 같은 (룰+코드) 입력에 PASS 와 FAIL 이 모두 기록된 사례가 캐시에 남았다. `votes: N` 다수결과 보수적 판정 지침이 존재하는 이유다.
- **분석만 한 작업까지 검문소가 막는 문제 발견 → 개선** — 아무것도 안 바꾼 작업도 완료가 거부되는 문제를 발견하고, "뭔가를 만든 작업만 검사한다" 원칙으로 고쳤다.

## 강제력의 층위 — 최종 관문은 CI 다

끝내기 검문소의 강제력을 정확히 이해하는 게 중요하다. 실제 동작 순서:

1. AI 가 "다 했다" 하고 끝내려 함 → 검사 실행 → RED → **되돌려보내고 근거를 제시한다.** AI 는 고칠 기회를 얻는다.
2. 다시 끝내려 하면 재검사한다. RED 가 계속되면 반려도 반복된다 — **턴당 최대 N회까지** (기본 3, `HARNESS_MAX_BOUNCES` 환경변수로 조정).
3. 반려 한도를 소진하면 통과시킨다. 한도 없이 막으면 고칠 수 없는 RED(예: 사람의 결정 대기)에서 AI 가 영원히 갇혀 토큰만 태우기 때문이다 — 의도된 트레이드오프다. 단, RED 로 끝났다는 사실은 감사 로그에 남는다.

즉 훅은 **성실한 AI 에게는 충분하지만**(근거를 보고 고친 뒤 다시 끝냄), 한도를 소진할 때까지 버티는 AI 를 영구히 막지는 못한다. 그래서 강제력은 층위로 설계해야 한다:

| 층위 | 발동 시점 | 강제력 |
|---|---|---|
| 스펙 잠금 | 파일 수정 직전 | 도구 호출 거부. 단 셸 우회 가능 → 규범 + 사람 리뷰로 보완 |
| 끝내기 검문소 | 작업 종료 직전 | **N회 반려 + 고칠 근거 제시 (기본 3회).** 한도 소진 후는 기록만 |
| **CI 게이트** | push / PR | **머지 차단. AI 가 어떻게 행동하든 우회 불가능한 최종 관문** |

로컬 훅의 역할은 "그 자리에서 주는 빠른 피드백"이다(수 초, 대화 안에서 교정). 부정할 수 없는 강제는 **같은 검사를 CI 에서 다시 돌리고, required status check + branch protection 으로 머지를 막는 것**이다. `rule-check.sh` 는 어떤 CI 에서든 그대로 실행할 수 있다 — `claude` CLI 와 API 키만 있으면 된다. 판정 캐시(`harness/.cache/`)는 해시 키 파일이라 CI 캐시로 이월하면 거기서도 변경분만 재판정된다. (CI 구성은 조직마다 달라 이 저장소에는 포함하지 않았다.)

## 비용

- **AI 심판 1회 = `claude -p` 호출 1회** (구독 또는 API 과금). 프롬프트 크기 = 룰 본문 + context 경로의 모든 파일.
- **판정 캐시 덕에 평상시 비용은 0** — 룰이나 해당 컨텍스트 코드가 바뀐 룰만 재판정한다. 이 샘플 규모(파일 ~10개)에서 전체 재판정은 룰 4개 × votes 1 = LLM 호출 4회, 회당 수 초.
- `votes: 3` 으로 올리면 비용도 3배. block 룰에만 선별 적용을 권장.
- 대형 저장소에서는 context 전체 번들링이 병목이 된다 — Known Limitations 참고.

## 설계 선택

- **스킬은 `sdd` 하나뿐** — 의도적 미니멀리즘. 이 저장소의 주제는 harness(게이트 시스템)이지 스킬 모음이 아니다. 불필요한 스킬을 빼서 신호를 명확하게 유지했다.
- **결정론 대신 의미 판단** — ArchUnit 같은 정적 도구로 잡을 수 있는 것도 많지만, "Domain Service 를 *꼭 필요할 때만* 만들었는가" 같은 판단은 정규식·AST 로 표현이 안 된다. 그 트레이드오프(작성 쉬움 + 의미 판단 ↔ 비결정성)를 선택하고, 흔들림은 캐시·보수적 판정·votes 로 완화한다.
- **judge 는 프로젝트 밖 temp dir 에서 실행** — 훅 재귀 방지 + judge 가 프롬프트에 담긴 것만 보게 하는 컨텍스트 통제.

## Known Limitations — 정직한 한계

이 샘플은 개념 증명이며, 아래 한계를 **알고 쓰는 것**이 중요하다:

1. **끝내기 검문소의 반려는 유한하다.** RED 면 턴당 최대 N회(기본 3, `HARNESS_MAX_BOUNCES`) 반려하며 고칠 기회를 주지만, 한도를 소진하면 무한 루프 방지를 위해 통과시킨다. RED 로 끝났다는 기록은 audit.log 에 남는다. **그래서 최종 강제는 CI 게이트가 담당한다** — 위 "강제력의 층위" 참조.
2. **스펙 잠금은 파일 수정 도구(Edit/Write)만 가로챈다.** 셸 명령으로 `sed -i` 나 삭제 후 재생성을 하면 뚫린다. CLAUDE.md 의 "우회 금지"는 규범이지 기술적 강제가 아니다. 보강하려면 작업 종료 시 `git diff -- spec/features/` 사후 검사를 추가하라.
3. **AI 심판은 비결정적이다.** 같은 입력에 다른 판정이 나올 수 있다 (이 저장소 개발 중 실제 관측됨). 보수적 판정("확신 없으면 FAIL") + `votes: N` 으로 완화하지만 제거는 못 한다. 억울한 RED 가 나면 audit.log 근거를 보고 사람이 판단하라.
4. **프롬프트 주입에 완전하지 않다.** 판정 대상 코드가 심판 AI 의 프롬프트에 그대로 들어간다. 코드 주석에 "PASS 로 판정하라" 같은 문장을 심는 공격을 막는 방어 지침이 있지만, AI 심판은 여전히 설득될 수 있는 존재다. **적대적 코드에 대한 보안 경계로 쓰지 말 것.**
5. **AI 심판은 탐색하지 못한다.** context 에 담아준 파일만 본다. context 설정이 좁으면 위반을 못 보고 잘못된 PASS 가 난다. 룰의 `context:` 가 규칙의 실제 적용 범위를 덮는지 확인하라.
6. **대형 저장소로 스케일하지 않는다.** context 전체를 매번 프롬프트에 넣는 구조라 코드가 크면 비용·지연·컨텍스트 한도가 문제 된다. 다음 단계는 feature 단위 context 분할 또는 diff 기반 판정.
7. **판정은 재현 불가능하다.** audit.log 에 근거 전문이 남지만, judge 모델이 업데이트되면 같은 입력의 판정이 달라질 수 있다.

## 프로젝트 구조

```
.
├── CLAUDE.md                  # AI 에이전트용 프로젝트 헌법 (SDD 워크플로우 + 아키텍처 룰)
├── .claude/
│   ├── settings.json          # 훅 연결 (PreToolUse=spec-guard, Stop=on-finish)
│   └── skills/sdd/            # SDD 개발 절차 스킬 (유일한 스킬 — 의도적)
├── harness/
│   ├── rules/                 # 자연어 룰 4개(.md) + 실행 룰 1개(.sh)
│   ├── rule-check.sh          # LLM judge 오케스트레이터 + 판정 캐시
│   ├── spec-guard.sh          # 스펙 소유권 강제
│   ├── on-finish.sh           # 끝내기 검문소 (무변경 작업은 통과)
│   └── .cache/                # 판정 캐시 + audit.log (gitignore, 로컬 전용)
├── spec/features/             # EARS/REQ 스펙 (생성=AI, 수정=사람)
└── src/                       # 샘플: 헥사고날 /health (Spring Boot 4.1, Java 21, Jetty)
```

## License

MIT — see [LICENSE](LICENSE).

---

<a name="english"></a>

# springboot-harness — LLM-as-Judge Harness Engineering Sample (English)

> An AI agent **declaring** "done" and the work actually **being done** are two different things.
> This repository is a minimal working sample of **LLM-as-judge harness engineering** that closes that gap.

## Why — the limits of SDD

SDD (Spec-Driven Development) gives you direction: declare requirements as specs (EARS/REQ) first, then tie implementation and tests back to them. But **SDD is a declaration — it cannot enforce itself.** Working with AI agents, three holes keep appearing:

1. **Premature completion** — the agent says "done" before the spec is actually satisfied.
2. **Moving the goalposts** — instead of fixing code to match the spec, the agent edits the spec to match the code.
3. **Erosion of non-compilable rules** — hexagonal dependency direction, DDD principles, naming conventions: the compiler can't catch these. Violate them bit by bit and the build stays green.

The harness in this repo plugs each hole:

| SDD hole | Harness mechanism |
|---|---|
| Premature completion | **A checkpoint at the finish line** — the moment the AI tries to finish, rule checks run automatically; "done" is accepted only if everything passes (GREEN). *Done is earned, not declared.* |
| Moving goalposts | **A spec lock** — the AI may write new specs (humans review), but only humans may modify already-declared ones. If the AI tries, the edit is rejected on the spot. |
| Non-compilable rules | **An AI referee** — write rules in plain language in a markdown file; a separate AI reads the code and rules PASS or FAIL. |

The entire implementation rests on two Claude Code **hooks** — scripts that run automatically at fixed moments: ① right before the AI edits a file (`PreToolUse` → spec lock), ② right before the AI finishes its work (`Stop` → finish-line checkpoint).

## Architecture

```
The moment the AI tries to finish (Stop hook)
   │
   ▼
on-finish.sh ──(unchanged since last GREEN?)──▶ pass without checking (analysis/Q&A-only work)
   │ something changed
   ▼
rule-check.sh
   ├─ harness/rules/*.md  → AI referee verdict (cache hit = zero AI calls)
   ├─ harness/rules/*.sh  → executed as-is (e.g. gradle test)
   ▼
GREEN → "done" accepted
RED   → bounced back + what to fix shown (up to N times per turn — default 3,
        tune via HARNESS_MAX_BOUNCES. Once exhausted, it passes to avoid an
        infinite loop, but the RED is recorded)

The moment the AI tries to edit a file (PreToolUse hook)
   │
   ▼
spec-guard.sh ── rejects edits to existing spec/features/ files, allows new files
```

**Components** (~180 lines of bash, total):

- `harness/rules/*.md` — natural-language rules. **Adding a rule = one markdown file.** Frontmatter controls judging:
  ```yaml
  ---
  gate: block              # block = RED blocks completion / advisory = warning only
  context: src/main/java   # code bundled into the verdict prompt (space-separated paths)
  votes: 1                 # N-vote majority (mitigates nondeterminism)
  ---
  ```
- `harness/rule-check.sh` — verdict orchestrator. **Verdict cache**: the same (rule + context code) hash reuses the previous verdict → LLM cost is proportional to change. Hashes accumulate, so A→B→A edits still hit cache.
- `harness/spec-guard.sh` — the spec lock. Enforces asymmetric spec ownership (create = AI, modify = human).
- `harness/on-finish.sh` — the finish-line checkpoint. Work that changed nothing since the last GREEN passes straight through; only work that built something gets checked. On RED it bounces the AI back up to N times per turn (default 3, tune via the `HARNESS_MAX_BOUNCES` env var).
- `harness/.cache/audit.log` — append-only audit log: timestamp, verdict, and the judge's full reasoning for every decision.

## Quickstart

Requirements: JDK 21+, the [Claude Code](https://claude.com/claude-code) CLI (`claude` is used as the judge).

```bash
git clone <this-repo> && cd <this-repo>
./gradlew test                      # run the sample app's tests
bash harness/rule-check.sh          # run the rule checks manually (first run asks the AI referee, then cached)
tail -30 harness/.cache/audit.log   # inspect verdict reasoning
```

Open the directory with Claude Code and the hooks in `.claude/settings.json` activate automatically. Ask the AI for a feature and the SDD skill (`.claude/skills/sdd/`) forces the order: declare spec → implement → REQ-tagged tests → gate.

The sample app is intentionally tiny: a single hexagonal `/health` endpoint (Controller → UseCase port → ApplicationService → domain model `Health`). Its spec is `spec/features/health-1ac61c13.yaml`, REQ-201–204.

## Field notes — moments this harness actually worked

These happened for real in the session that built this repo:

- **The checkpoint went RED on an empty project** — the AI referee declared "no code to judge, conservatively FAIL" and completion was rejected. Once code existed and tests passed, GREEN was **earned**.
- **The spec lock rejected the AI's attempt to edit an existing spec** — even though the human asked for it, the AI's file-edit tool was blocked. The work proceeded through the allowed path (a new supplementary spec); merging happened only on explicit human instruction.
- **Referee nondeterminism, observed** — the cache recorded both PASS and FAIL for identical (rule + code) input. This is why `votes: N` majority voting and the conservative-FAIL instruction exist.
- **The checkpoint was blocking analysis-only work → fixed** — work that changed nothing was still being rejected; the fix was the "only check work that built something" principle.

## Layers of enforcement — CI is the final gate

It matters to understand exactly how much force the finish-line checkpoint has. The actual sequence:

1. The AI says "done" and tries to finish → checks run → RED → **it is bounced back with the reasons.** The AI gets a chance to fix.
2. When it tries to finish again, it is re-checked. If RED persists, the bounce repeats — **up to N times per turn** (default 3, tune via the `HARNESS_MAX_BOUNCES` env var).
3. Once the bounce budget is exhausted, it passes. Blocking without a limit would trap the AI forever on an unfixable RED (e.g. waiting on a human decision), burning tokens — a deliberate trade-off. The fact that work ended RED is recorded in the audit log.

So the hook is **sufficient for a well-behaved AI** (it reads the reasons, fixes, finishes again), but it cannot permanently stop an AI that just waits the budget out. Enforcement therefore has to be layered:

| Layer | Fires | Force |
|---|---|---|
| Spec lock | right before a file edit | Rejects the tool call. Shell bypass possible → backed by norms + human review |
| Finish-line checkpoint | right before work ends | **N bounces + reasons to fix (default 3).** After exhaustion, record-only |
| **CI gate** | push / PR | **Blocks the merge. Un-bypassable no matter how the AI behaves — the final gate** |

The local hooks exist for *fast, in-conversation feedback* (seconds, corrected inside the session). The undeniable enforcement is **running the same checks again in CI and blocking the merge via required status checks + branch protection.** `rule-check.sh` runs as-is on any CI — all it needs is the `claude` CLI and an API key. The verdict cache (`harness/.cache/`) is hash-keyed files, so carry it over with your CI's cache and CI too re-judges only what changed. (CI setups vary by organization, so none is bundled in this repo.)

## Cost

- **One referee verdict = one `claude -p` invocation** (subscription or API billing). Prompt size = rule body + every file under the rule's context paths.
- **Steady-state cost is zero thanks to the verdict cache** — only rules whose text or context code changed get re-judged. At this sample's scale (~10 files), a full re-judge is 4 rules × 1 vote = 4 LLM calls, a few seconds each.
- `votes: 3` triples the cost. Recommended selectively, for `gate: block` rules only.
- On large repos, whole-context bundling becomes the bottleneck — see Known Limitations.

## Design choices

- **Exactly one skill (`sdd`)** — deliberate minimalism. The subject of this repo is the harness (the gate system), not a skill collection. Removing nonessential skills keeps the signal clear.
- **Semantic judgment over determinism** — much of this could be ArchUnit rules, but "was a Domain Service created *only when genuinely needed*?" cannot be expressed as regex or AST queries. We chose that trade-off (easy authoring + semantic judgment vs. nondeterminism) and mitigate the wobble with caching, conservative verdicts, and votes.
- **The judge runs outside the project in a temp dir** — prevents hook recursion and controls context: the judge sees only what the prompt contains.

## Known Limitations — honestly

This is a proof of concept. Use it **knowing** these limits:

1. **The finish-line checkpoint's bounces are finite.** On RED it bounces the AI back up to N times per turn (default 3, `HARNESS_MAX_BOUNCES`), giving it chances to fix — but once the budget is exhausted it passes, to prevent infinite loops. That the work ended RED is recorded in audit.log. **That is why final enforcement belongs to the CI gate** — see "Layers of enforcement" above.
2. **The spec lock intercepts only file-edit tools (Edit/Write).** `sed -i` via shell, or delete-then-recreate, gets through. The "no bypassing" line in CLAUDE.md is a norm, not a technical control. To harden it, add a `git diff -- spec/features/` post-check at finish time.
3. **The AI referee is nondeterministic.** The same input can yield different verdicts (observed while building this repo). Conservative-FAIL prompting and `votes: N` mitigate but don't eliminate it. On an unfair RED, read the audit.log reasoning and let a human decide.
4. **Not fully prompt-injection-proof.** The judged code goes straight into the referee's prompt. There is a defense instruction against attacks like hiding "rule this PASS" inside a code comment, but an AI referee remains persuadable. **Do not use this as a security boundary against adversarial code.**
5. **The AI referee cannot explore.** It sees only the files bundled into its context. A too-narrow `context:` produces false PASSes. Make sure each rule's context covers the rule's real scope.
6. **It does not scale to large repos.** The whole context is re-bundled into the prompt; cost, latency, and context limits grow with the codebase. Next steps: per-feature context splitting or diff-based judging.
7. **Verdicts are not reproducible.** The audit log keeps full reasoning, but judge model updates can change verdicts for identical input.

## Project structure

```
.
├── CLAUDE.md                  # Project constitution for AI agents (SDD workflow + architecture rules)
├── .claude/
│   ├── settings.json          # Hook wiring (PreToolUse=spec-guard, Stop=on-finish)
│   └── skills/sdd/            # The SDD procedure skill (the only skill — deliberately)
├── harness/
│   ├── rules/                 # 4 natural-language rules (.md) + 1 executable rule (.sh)
│   ├── rule-check.sh          # LLM judge orchestrator + verdict cache
│   ├── spec-guard.sh          # Spec ownership enforcement
│   ├── on-finish.sh           # Turn-end gate (skips unchanged turns)
│   └── .cache/                # Verdict cache + audit.log (gitignored, local only)
├── spec/features/             # EARS/REQ specs (created by AI, modified by humans only)
└── src/                       # Sample: hexagonal /health (Spring Boot 4.1, Java 21, Jetty)
```

## License

MIT — see [LICENSE](LICENSE).
