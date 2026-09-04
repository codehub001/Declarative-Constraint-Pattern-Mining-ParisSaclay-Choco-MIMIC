#!/usr/bin/env bash
# Compiles your code (packages core, apriori, lcm, huim, cp excluding
# cp.choco, bench, spmf, mains) and runs the verification suite (AllTests).
# No network connection, no Maven, no third-party library is needed for
# this script: only javac/java (JDK 17+) are required.
#
# The code for Milestones 6-7 (constraint programming, package cp.choco)
# is NOT compiled by this script: it depends on Choco Solver / chocominer
# and builds separately with the provided Maven pom.xml (see README.md,
# section "Constraint Programming (cp.choco)").
set -euo pipefail
cd "$(dirname "$0")"

rm -rf out
mkdir -p out/classes

find src/main/java -name "*.java" ! -path "*/cp/choco/*" > /tmp/_template_main_sources.txt
# JUnit tests (*Test.java, e.g. the Milestone 8 three-way test) need Maven and the
# cp.choco classes: they are run with `mvn test`, not by this script.
find src/test/java -name "*.java" ! -name "*Test.java" > /tmp/_template_test_sources.txt

echo "== Compilation =="
javac -d out/classes -encoding UTF-8 @/tmp/_template_main_sources.txt @/tmp/_template_test_sources.txt

echo "== Running the verification suite =="
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp out/classes fr.parissaclay.dkai.mining.AllTests
