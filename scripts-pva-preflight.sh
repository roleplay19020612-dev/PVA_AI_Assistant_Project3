#!/usr/bin/env bash
set -u
ROOT="$(cd "$(dirname "$0")" && pwd)"
PASS=0; WARN=0; FAIL=0
ok(){ printf ' [OK] %s\n' "$1"; PASS=$((PASS+1)); }
warn(){ printf ' [WARN] %s\n' "$1"; WARN=$((WARN+1)); }
fail(){ printf ' [FAIL] %s\n' "$1"; FAIL=$((FAIL+1)); }
section(){ printf '\n== %s ==\n' "$1"; }
section 'Project files'
[ -f "$ROOT/settings.gradle.kts" ] && ok 'settings.gradle.kts' || fail 'settings.gradle.kts missing'
[ -f "$ROOT/build.gradle.kts" ] && ok 'root build.gradle.kts' || fail 'root build.gradle.kts missing'
[ -f "$ROOT/app/build.gradle.kts" ] && ok 'app/build.gradle.kts' || fail 'app/build.gradle.kts missing'
[ -f "$ROOT/gradlew" ] && ok 'Gradle wrapper script' || fail 'gradlew missing'
[ -s "$ROOT/gradle/wrapper/gradle-wrapper.jar" ] && ok 'Gradle wrapper JAR' || fail 'gradle-wrapper.jar missing'
[ -f "$ROOT/gradle/wrapper/gradle-wrapper.properties" ] && ok 'Gradle wrapper properties' || fail 'wrapper properties missing'
section 'Java'
if command -v java >/dev/null 2>&1; then
  JAVA_LINE="$(java -version 2>&1 | head -n 1)"; printf ' %s\n' "$JAVA_LINE"
  if java -version 2>&1 | grep -Eq 'version "(17|21)([.\"]|$)'; then ok 'JDK 17 or 21 detected'; else warn 'Use JDK 17 (Project 2 proven profile) or confirm AGP compatibility'; fi
else fail 'Java not found'; fi
section 'Android SDK'
SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
if [ -z "$SDK" ] && [ -f "$ROOT/local.properties" ]; then SDK="$(sed -n 's/^sdk.dir=//p' "$ROOT/local.properties" | head -n 1 | sed 's/\\\\:/\:/g')"; fi
if [ -n "$SDK" ] && [ -d "$SDK" ]; then
  ok "SDK directory: $SDK"
  [ -d "$SDK/platforms/android-35" ] && ok 'Android platform 35' || warn 'Android platform 35 not found'
  [ -d "$SDK/build-tools/35.0.0" ] || [ -d "$SDK/build-tools/35.0.1" ] || [ -d "$SDK/build-tools/35.0.2" ] && ok 'Android build-tools 35.x found' || warn 'Android build-tools 35.x not found; install from SDK Manager'
else warn 'Android SDK path not configured; set it in AndroidIDE or local.properties'; fi
section 'Native toolchain (future llama.cpp integration)'
if [ -n "${ANDROID_NDK_HOME:-${ANDROID_NDK_ROOT:-}}" ]; then ok 'NDK environment variable is set'; else warn 'NDK not configured in this environment; needed when native llama.cpp build is added'; fi
if command -v cmake >/dev/null 2>&1; then ok "CMake: $(cmake --version | head -n1)"; else warn 'CMake not installed'; fi
section 'Project configuration'
grep -q 'versionName = "1.2.7-dev"' "$ROOT/app/build.gradle.kts" && ok 'Version 1.2.7-dev' || fail 'Version mismatch'
grep -q 'compileSdk = 35' "$ROOT/app/build.gradle.kts" && ok 'compileSdk 35' || fail 'compileSdk mismatch'
grep -q 'minSdk = 26' "$ROOT/app/build.gradle.kts" && ok 'minSdk 26' || fail 'minSdk mismatch'
grep -q 'distributionUrl=.*gradle-8.9-bin.zip' "$ROOT/gradle/wrapper/gradle-wrapper.properties" && ok 'Gradle 8.9 wrapper profile' || warn 'Gradle wrapper version differs from Project 2 profile'
section 'Summary'
printf 'Passed: %s | Warnings: %s | Failed: %s\n' "$PASS" "$WARN" "$FAIL"
if [ "$FAIL" -gt 0 ]; then exit 2; fi
if [ "$WARN" -gt 0 ]; then exit 1; fi
exit 0
