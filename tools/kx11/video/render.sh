#!/usr/bin/env bash
# Render only the standalone bench. Requires JDK 21 and ffmpeg with libx264.
set -euo pipefail
cd "$(dirname "$0")/../../.."
src="${1:-build/kx11/android}"
out="${2:-build/kx11/Natro-KX11-5km.mp4}"
python3 -B tools/kx11/video/check.py "$src"
mkdir -p build/kx11/video "$(dirname "$out")"
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d build/kx11/video tools/kx11/video/*.java
java -Xmx1350m -Djava.awt.headless=true -cp build/kx11/video Trip "$src" |
    ffmpeg -loglevel error -y -f rawvideo -pix_fmt bgr24 -s 1920x1080 -r 24 -i - -an \
    -c:v libx264 -threads 5 -preset veryfast -crf 16 -pix_fmt yuv420p -movflags +faststart "$out"
python3 -B tools/kx11/video/check.py "$src" "$out"
