#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Run from any directory in a full clone with the listed build commits.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
repo=$(git -C "$here" rev-parse --show-toplevel)
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
base=app/src/main/java
pkg=dezz/status/widget/phone/transport/v2
while read -r version rev; do
    dir=$out/$version
    mkdir -p "$dir/classes"
    git -C "$repo" archive "$rev" -- "$base/$pkg" | tar -xf - -C "$dir"
    java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d "$dir/classes" \
        -sourcepath "$dir/$base" "$here/RouteHistory21.java"
    java -ea -cp "$dir/classes" dezz.status.widget.phone.transport.v2.RouteHistory21 "$version"
done <<'REVISIONS'
3.8.9 c3c399837097679a16df5ac803ab9c52dad4105d
3.9.0 a825cd1f6b5d9b44af7f4beed62d3f5b1a758aa6
3.9.1 6a768da31ab77921e17f7a134fe71e82c0cc384c
3.9.2 61bda99abbdf97018c879320f6a42af446e18043
3.9.3 4c0b64fcbea80a63d689fb9dcce760799cfd3f0b
3.9.4 c3abeea0b550661c1901a800c49f86b38757e4fe
3.9.5 b72697c05e585736520bfa7ff63ae25239181c50
3.9.6 8da2421028f6b863534450074accbf7e4883aab3
3.9.7 f10cfd8cfb0c1aac118ba7e0c70755934b6f9ac3
3.9.8 8296b2f110f96398d25bbf342671bc06128bee15
3.9.9 48bc6c1b0766b82ec2be46a3a050b6bb6fa206de
4.0.0 e2753d3d757df181f566a3e2b458ebf63c7f9605
4.0.1 0b7e87670572afd575a157365007deb04445f35d
4.0.2 a8447e2424bbef11c3071bfe1223941a34bea55f
4.0.3 92261c087a21e6e20680fdcfa10fcc94595cbe25
4.0.4 bf66d5d9a6b8204f4da6b9956121fa9db21532ec
REVISIONS
