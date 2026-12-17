#!/bin/bash
# 안드로이드 에뮬레이터를 켜고 부팅이 끝날 때까지 기다린다.
# 사용법: ./startup.sh [AVD 이름]
source "$(dirname "$0")/emulator-common.sh"

if [ -n "$(find_serial)" ]; then echo "이미 켜져 있습니다: $avd"; exit 0; fi

log="${TMPDIR:-/tmp}/emulator-$avd.log"
nohup "$sdk/emulator/emulator" -avd "$avd" >"$log" 2>&1 &
pid=$!
echo "켜는 중: $avd"
for _ in $(seq 90); do
  if ! kill -0 "$pid" 2>/dev/null; then
    echo "에뮬레이터가 켜지지 않았습니다. 로그: $log" >&2; tail -5 "$log" >&2; exit 1
  fi
  serial=$(find_serial)
  if [ -n "$serial" ] && [ "$("$adb" -s "$serial" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ]; then
    echo "켜졌습니다: $avd ($serial)"; exit 0
  fi
  sleep 2
done
echo "3분 안에 부팅이 끝나지 않았습니다. 로그: $log" >&2; exit 1
