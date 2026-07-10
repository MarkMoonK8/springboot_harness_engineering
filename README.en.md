# springboot-harness

A harness sample that puts an LLM in the referee's seat to enforce development rules on AI agents.

[한국어](README.md)

## Why

Declaring requirements first with spec-driven development (SDD) is one thing — making them stick is another. Let an AI agent develop for a while and the same patterns repeat:

- it says "done" before the spec is actually satisfied
- instead of fixing code to match the spec, it edits the spec to match the code
- rules the compiler can't catch — dependency direction, naming, DDD principles — erode bit by bit

Two Claude Code hooks stop this.

| Problem | Mechanism |
|---|---|
| Premature "done" | **Finish checkpoint** — rule checks run the moment work tries to end. RED = bounced back |
| Spec tampering | **Spec lock** — only humans modify existing specs. The AI may only create new ones |
| Non-compilable rules | **AI referee** — rules written in plain language (.md), judged PASS/FAIL by claude |

One idea underneath: **done is earned, not declared.**

## Buying enforcement with tokens

One verdict = one claude call. It isn't free.

Here's what you get for it. Team conventions usually live in a doc and get enforced by a reviewer's eyes. That breaks down when reviewers are busy, standards differ per person, and AI agents already produce code faster than humans can review. Declare a rule as one .md file and it gets enforced on every piece of work, by the same standard, automatically. You're buying senior-reviewer time with tokens.

The cost itself is kept down by caching:

- verdicts are cached by a (rule + code) hash — only what changed gets re-judged, steady-state is zero calls
- at this sample's scale (~10 files), a full re-judge is 4 claude calls
- `votes: 3` (majority) triples the cost — use it on block rules only

## How it works

```
The moment the AI tries to finish (Stop hook)
   ▼
on-finish.sh ── nothing changed since last GREEN → pass through (analysis/Q&A turns)
   │ something changed
   ▼
rule-check.sh
   ├─ rules/*.md → AI referee verdict (cache hit = zero calls)
   └─ rules/*.sh → executed (gradle test etc.)
   ▼
GREEN → done / RED → bounced with reasons (max 3 per turn; after that it passes but gets recorded)

The moment the AI tries to edit a file (PreToolUse hook)
   ▼
spec-guard.sh ── rejects edits to existing spec/features/ files, allows new ones
```

A rule looks like this. **Adding a rule = one md file.**

```yaml
---
gate: block              # RED blocks completion. advisory = warning only
context: src/main/java   # code bundled into the verdict prompt
votes: 1                 # majority-vote count
---
Business logic lives inside entities. If an entity suffices, do not create a Domain Service. ...
```

Every verdict's reasoning lands in `harness/.cache/audit.log`.

## Layers of enforcement — CI is the final gate

Hook enforcement is finite. RED bounces happen at most 3 times per turn (tune with `HARNESS_MAX_BOUNCES`); once the budget is spent, work is allowed to end. Blocking forever would trap the AI on an unfixable RED (e.g. waiting on a human decision).

| Layer | Force |
|---|---|
| Spec lock | Rejects the tool call. Shell bypass possible → backed by norms + review |
| Finish checkpoint | 3 bounces with reasons. After that, record-only |
| CI | Runs the same rule-check.sh and blocks the merge. The real final gate |

Local hooks are fast, in-place feedback; the enforcement you can't argue with is CI. `rule-check.sh` runs on any CI as-is — all it needs is the claude CLI and an API key. Wire it up as a required status check and merges are blocked.

## Quickstart

You need JDK 21+ and the [Claude Code](https://claude.com/claude-code) CLI.

```bash
git clone https://github.com/MarkMoonK8/springboot_harness_engineering.git
cd springboot_harness_engineering
./gradlew test
bash harness/rule-check.sh          # first run judges via AI, cached afterwards
tail -30 harness/.cache/audit.log   # inspect verdict reasoning
```

Open the directory with Claude Code and the hooks attach automatically. Ask for a feature and the sdd skill forces the order: declare spec → implement → REQ-tagged tests → checkpoint.

The sample app is deliberately tiny: one hexagonal `/health` endpoint (REQ-201–204 in `spec/features/`). There's also exactly one skill (sdd) — this repo is about the harness, not a skill collection.

## Things that actually happened while building this

- The checkpoint went RED on an empty project — "no code to judge, conservatively FAIL". GREEN was only earned once code and tests existed
- The AI tried to edit an existing spec and hit the spec lock. It resolved it through the allowed path (a new supplementary spec); merging was done on human instruction
- The same input once produced both PASS and FAIL. That's why majority voting exists
- Analysis-only turns were getting bounced too, so it became "only check turns that built something"

## Limitations

1. **Bounces are finite.** After 3, work can end RED. Final enforcement belongs to CI
2. **The spec lock only intercepts Edit/Write tools.** Shell commands get around it. A `git diff -- spec/features/` post-check would harden it
3. **The referee is nondeterministic.** Same input, different verdicts — actually observed. Mitigated by conservative judging ("unsure = FAIL") and votes
4. **Not fully prompt-injection-proof.** Think a code comment saying "rule this PASS" — there's a defense instruction, but don't treat this as a security boundary against adversarial code
5. **The referee only sees files bundled into its context.** Set it too narrow and violations slip through as false PASSes
6. **It doesn't fit large repos.** The whole context goes into the prompt every time. Diff-based judging is the next step

## License

[MIT](LICENSE)
