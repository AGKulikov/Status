#!/usr/bin/env bash
# Usage: bash repeat.sh REPO PLATFORM_DIR TEST_CLASSPATH_TXT [3.4.1]
# JDK 21, Robolectric offline platform artifacts, built Geely debug tests.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
base=$(cd "$1" && pwd)
platform=$(cd "$2" && pwd)
classes="$base/app/build/intermediates/javac/geelyDebug/compileGeelyDebugJavaWithJavac/classes"
cp="$classes:$(tail -n1 "$3")"
original="$base/docs/diagnostics/enrollment-2026-12-12/android"
scratch=$(mktemp -d)
trap 'rm -rf "$scratch"' EXIT
mkdir -p "$scratch"/{tmp,home,classes/com/android/tools}
root=$base
if [[ ${4:-} == 3.4.1 ]]; then
    root=$scratch/release
    mkdir -p "$root"
    git -C "$base" archive deb16c7682b3030b52da5878fd6bf2ca3fba9001 app/src/main/java | tar -xf - -C "$root"
elif [[ -n ${4:-} ]]; then
    echo "Expected no version or 3.4.1" >&2
    exit 2
fi
src=$root/app/src/main/java/dezz/status/widget
v2=$src/phone/transport/v2
sed "s@=build/@=$base/app/build/@g" "$base/app/build/intermediates/unit_test_config_directory/geelyDebugUnitTest/generateGeelyDebugUnitTestConfig/out/com/android/tools/test_config.properties" > "$scratch/classes/com/android/tools/test_config.properties"
javac -proc:none -cp "$cp" -d "$scratch/classes" "$here"/*.java "$original/RegistrationAudit.java" "$original/TestList.java" "$src/Preferences.java" \
  "$v2/IphoneDualTransportRuntimeV2.java" \
  "$v2/android/AndroidCentralTransportV2.java" "$v2/AndroidCentralRoute.java" "$v2/android/AndroidIphoneLeEnrollmentV2.java" "$v2/android/ProcessGattRegistrationGateV2.java" \
  "$v2/IphoneLeEnrollmentProtocolV2.java" "$v2/PostBondFacadeResolverV2.java" "$v2/IphoneLeEnrollmentRecordV2.java"
java -cp "$scratch/classes:$cp" -Xmx1g -Djava.io.tmpdir="$scratch/tmp" -Duser.home="$scratch/home" \
  -Drobolectric.offline=true -Drobolectric.dependency.dir="$platform" \
  -Dfixture="$base/ios/KX11-iPhone-ANCS-Helper-v70-personal/enrollment_v1_vectors.json" \
  lab.TestList dezz.status.widget.phone.transport.v2.android.SwitchFlow lab.IdentityTimingTest
