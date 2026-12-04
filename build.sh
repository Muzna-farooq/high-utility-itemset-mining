#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p out/classes
find src/main/java src/test/java -name '*.java' > out/sources.txt
javac --release 17 -encoding UTF-8 -d out/classes @out/sources.txt
java -cp out/classes fr.parissaclay.dkai.mining.HUIMValidation
java -cp out/classes fr.parissaclay.dkai.mining.SPMFHarnessValidation
java -cp out/classes fr.parissaclay.dkai.mining.mains.MainMilestone4
java -cp out/classes fr.parissaclay.dkai.mining.mains.MainMilestone5
