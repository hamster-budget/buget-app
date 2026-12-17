#!/bin/bash
# 안드로이드 에뮬레이터를 끈다.
# 사용법: ./shutdown.sh [AVD 이름]
source "$(dirname "$0")/emulator-common.sh"

serial=$(find_serial)
if [ -z "$serial" ]; then echo "이미 꺼져 있습니다: $avd"; exit 0; fi

"$adb" -s "$serial" emu kill >/dev/null
echo "끄는 중: $avd"
for _ in $(seq 30); do
  if [ -z "$(find_serial)" ]; then echo "꺼졌습니다: $avd"; exit 0; fi
  sleep 1
done
echo "30초 안에 꺼지지 않았습니다: $avd" >&2; exit 1
