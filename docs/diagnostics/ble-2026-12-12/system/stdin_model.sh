#!/bin/bash
# Host-only model: a child command is allowed to read stdin. Never calls adb.
set -eu
mock_probe() { cat >/dev/null; }
probe_list() {
    local mode="$1" n="$2" i path count=0
    while IFS= read -r path; do
        if [ "$mode" = isolated ]; then mock_probe </dev/null; else mock_probe; fi
        count=$((count+1))
    done < <(for ((i=0;i<n;++i)); do printf 'item-%s\n' "$i"; done)
    printf '%s: %s/%s\n' "$mode" "$count" "$n"
    if [ "$mode" = isolated ]; then test "$count" = "$n"; else test "$count" = 1; fi
}
for n in 12 2; do
    probe_list shared "$n"
    probe_list isolated "$n"
done
