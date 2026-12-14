#!/usr/bin/env bash
# 一键编译并运行 Mini-Handler 实验（只需 JDK 17+，无需 Android SDK）
set -euo pipefail
cd "$(dirname "$0")"
rm -rf out
javac -encoding UTF-8 -d out *.java
java -cp out Main
