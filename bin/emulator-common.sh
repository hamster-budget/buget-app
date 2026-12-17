# startup.sh와 shutdown.sh가 함께 쓰는 설정. 직접 실행하지 않는다.
set -euo pipefail

sdk="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
adb="$sdk/platform-tools/adb"
avd="${1:-Medium_Phone_API_36.0}"

# 켜져 있는 에뮬레이터 중 이름이 $avd인 것의 adb 시리얼. 없으면 빈 문자열.
find_serial() {
  local serial name
  for serial in $("$adb" devices | awk '/^emulator-/ {print $1}'); do
    name=$("$adb" -s "$serial" emu avd name 2>/dev/null | tr -d '\r' | sed -n 1p || true)
    if [ "$name" = "$avd" ]; then echo "$serial"; return; fi
  done
}
