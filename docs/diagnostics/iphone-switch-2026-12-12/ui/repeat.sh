#!/usr/bin/env bash
# Usage: bash repeat.sh REPO PLATFORM_DIR TEST_CLASSPATH_TXT
# JDK 21, Robolectric offline platform artifacts, built Geely debug tests.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
base=$(cd "$1" && pwd)
platform=$(cd "$2" && pwd)
classes="$base/app/build/intermediates/javac/geelyDebug/compileGeelyDebugJavaWithJavac/classes"
cp="$classes:$(tail -n1 "$3")"
src=$base/app/src/main/java/dezz/status/widget
v2=$src/phone/transport/v2
scratch=$(mktemp -d)
trap 'rm -rf "$scratch"' EXIT
mkdir -p "$scratch"/{tmp,home,classes/com/android/tools}
sed "s@=build/@=$base/app/build/@g" "$base/app/build/intermediates/unit_test_config_directory/geelyDebugUnitTest/generateGeelyDebugUnitTestConfig/out/com/android/tools/test_config.properties" > "$scratch/classes/com/android/tools/test_config.properties"
javac -proc:none -cp "$cp" -d "$scratch/classes" "$here"/*.java \
  "$base/docs/diagnostics/enrollment-2026-12-12/android/TestList.java" \
  "$src/PhoneConnectorSettingsActivity.java" "$src/phone/PhoneConnectorController.java" \
  "$src/Preferences.java" "$src/settings/SettingsPreferences.java" "$src/settings/SettingsEditSession.java" \
  "$v2/IphoneDualTransportRuntimeV2.java" "$v2/android/AndroidIphoneBleStateStoreV2.java" "$v2/AndroidCentralRoute.java" \
  "$base/app/src/test/java/dezz/status/widget/phone/transport/v2/IphoneDualTransportRuntimeV2Test.java" \
  "$v2/IphoneLeEnrollmentRecordV2.java"
java -cp "$scratch/classes:$cp" -Xmx1g -Djava.io.tmpdir="$scratch/tmp" -Duser.home="$scratch/home" \
  -Drobolectric.offline=true -Drobolectric.dependency.dir="$platform" lab.TestList lab.PhoneSwapTest
