#!/usr/bin/env bash
# spec-guard — 사람이 소유한 '의도'(spec/features)를 AI 의 변조로부터 지킨다.
#
# 규칙: 신규 스펙 '생성'은 허용, 기존 스펙 '수정'은 차단.
#   - 생성 = 골대를 세우는 것. 요구(제약)가 늘어날 뿐이라 허용 (SDD: AI 가 초안 작성)
#   - 수정 = 골대를 옮기는 것. AI 가 코드에 맞춰 의도를 바꾸는 걸 차단 (사람만 가능)
# 다른 걸 보호하려면 아래 PROTECTED 만 바꾸면 된다.
PROTECTED="spec/features/"

input=$(cat)   # 편집하려는 도구 정보(JSON)가 들어온다
if command -v python3 >/dev/null 2>&1; then
  fp=$(printf '%s' "$input" | python3 -c 'import sys,json;print(json.load(sys.stdin).get("tool_input",{}).get("file_path",""))' 2>/dev/null)
else
  fp=$(printf '%s' "$input" | grep -oE '"file_path"[^"]*"[^"]*"' | head -1 | sed -E 's/.*"([^"]*)"$/\1/')
fi

case "$fp" in
  *"$PROTECTED"*)
    if [ -f "$fp" ]; then
      echo "차단: '$fp' 는 이미 선언된 의도(스펙)입니다. AI는 기존 스펙을 수정할 수 없습니다." >&2
      echo "의도 변경은 사람이 직접 하세요. (신규 스펙 '생성'은 허용됩니다)" >&2
      exit 2   # exit 2 = 막기
    fi
    # 존재하지 않는 파일 = 신규 스펙 생성 → 허용 (사람이 git diff 로 검토)
    ;;
esac
exit 0          # exit 0 = 허용
