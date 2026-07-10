#!/usr/bin/env bash
# 규칙: 테스트가 실제로 통과하는가. (gradle test)
# 이 규칙을 끄려면 이 파일을 지우거나 이름을 바꾸면 된다.
#
# 규칙 계약:  $1 = 프로젝트 루트,  exit 0 = 통과 / 그 외 = 실패
ROOT="${1:-.}"
cd "$ROOT"
if [ -x ./gradlew ]; then ./gradlew test -q; else gradle test -q; fi
