#!/usr/bin/env bash
# on-finish — AI가 작업을 끝내려 할 때, 규칙(check)이 RED면 완료를 막는다.
#
# '완료'는 선언이 아니라 획득이다: check 가 GREEN이어야 끝낼 수 있다.
#   - GREEN 을 획득한 상태에서 아무것도 안 바꾼 턴(분석/질문)은 판정 없이 통과한다.
#   - RED 면 턴당 최대 MAX_BOUNCES 회까지 반려하며 근거를 제시한다 (고칠 기회).
#   - 한도를 넘으면 무한 루프 방지를 위해 통과시키되, RED 였음을 기록한다.
#     이 지점부터의 최종 강제는 CI 게이트의 몫이다 (README '강제력의 층위' 참조).
input=$(cat)

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
CACHE="$ROOT/harness/.cache"
mkdir -p "$CACHE"

MAX_BOUNCES="${HARNESS_MAX_BOUNCES:-3}"   # 턴당 반려 한도. 환경변수로 조정 (0=반려 없음)

# 새 턴의 첫 종료 시도면 반려 카운터 리셋
# (stop_hook_active 는 "이 훅이 이번 턴에 이미 한 번 막았다"는 Claude Code 의 표시 —
#  즉 이 표시가 없으면 새 턴의 첫 시도다)
if ! printf '%s' "$input" | grep -q '"stop_hook_active": *true'; then
  echo 0 > "$CACHE/bounce-count"
fi

# 게이트 대상(코드/스펙/룰/빌드) 해시가 마지막 GREEN 과 같으면 판정 없이 통과.
# 'GREEN 과 같을 때만'인 이유: RED 반려 직후의 무수정 재시도가 '무변경'으로
# 빠져나가면 반려 카운트가 무력화되기 때문. (harness 스크립트 자체는 판정 대상 아님)
state=$( { find "$ROOT/src" "$ROOT/spec" "$ROOT/harness/rules" -type f 2>/dev/null | sort | xargs cat 2>/dev/null
           cat "$ROOT/build.gradle" "$ROOT/settings.gradle" 2>/dev/null
         } | shasum -a 256 | cut -d' ' -f1 )
if [ -f "$CACHE/last-green-state" ] && [ "$state" = "$(cat "$CACHE/last-green-state")" ]; then
  echo "[$(date '+%Y-%m-%d %H:%M:%S')] on-finish: skip — 마지막 GREEN 이후 변경 없음 hash=${state:0:12}" >> "$CACHE/audit.log"
  exit 0
fi

out="$(bash "$ROOT/harness/rule-check.sh" 2>&1)"
if [ $? -eq 0 ]; then
  printf '%s\n' "$state" > "$CACHE/last-green-state"   # GREEN 획득 상태 기록
  echo 0 > "$CACHE/bounce-count"
  exit 0
fi

# RED — 반려 카운터 증가
count=$(cat "$CACHE/bounce-count" 2>/dev/null | tr -cd '0-9'); count="${count:-0}"
count=$((count+1)); echo "$count" > "$CACHE/bounce-count"

if [ "$count" -le "$MAX_BOUNCES" ]; then
  echo "[$(date '+%Y-%m-%d %H:%M:%S')] on-finish: RED — 반려 ${count}/${MAX_BOUNCES} hash=${state:0:12}" >> "$CACHE/audit.log"
  echo "완료할 수 없습니다 — 규칙 RED (반려 ${count}/${MAX_BOUNCES}). 아래를 고치세요:" >&2
  printf '%s\n' "$out" | tail -20 >&2
  exit 2
fi

# 한도 소진 — 무한 루프 방지를 위해 통과. 단, RED 로 끝났음을 감사 로그에 남긴다.
echo "[$(date '+%Y-%m-%d %H:%M:%S')] on-finish: RED 지속 — 반려 한도(${MAX_BOUNCES}회) 소진, 통과 허용. 최종 강제는 CI 몫 hash=${state:0:12}" >> "$CACHE/audit.log"
echo "경고: 반려 한도(${MAX_BOUNCES}회)를 소진해 종료를 허용합니다. 게이트는 여전히 RED 입니다 — audit.log 확인." >&2
exit 0
