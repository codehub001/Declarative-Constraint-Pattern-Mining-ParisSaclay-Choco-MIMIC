#!/usr/bin/env bash
# Regenerates the Milestone 9 timings (results/m9_timings.csv) and figures (results/figures/).
# Run from anywhere; it moves to the repository root itself. On Windows, use Git Bash.
#
#   ./run_experiments.sh                      # full protocol: diagnoses + mushroom (long)
#   ./run_experiments.sh --datasets diagnoses # only one dataset
#   ./run_experiments.sh --alphas 10 --reps 3 # quick test run
#
# All options are passed on to MainMilestone9Experiments (see its Javadoc).
# Needs: Java 17+, Maven (network access to Maven Central the first time),
# and, for the figures only, Python 3 with matplotlib (pip install matplotlib).
set -euo pipefail
cd "$(dirname "$0")"

echo "== Compilation (Maven) =="
mvn -q compile
mvn -q dependency:build-classpath -Dmdep.outputFile=target/classpath.txt

case "$(uname -s)" in
  MINGW*|MSYS*|CYGWIN*) SEP=';' ;;
  *) SEP=':' ;;
esac
CP="target/classes${SEP}$(cat target/classpath.txt)"

echo "== Experiments =="
java -cp "$CP" fr.parissaclay.dkai.mining.cp.choco.MainMilestone9Experiments "$@"

echo "== Figures =="
PY=""
for candidate in python3 python py; do
  if command -v "$candidate" >/dev/null 2>&1 && "$candidate" -c "import matplotlib" >/dev/null 2>&1; then
    PY="$candidate"
    break
  fi
done
if [ -z "$PY" ]; then

  #Sorry..... We all did the thing seperatly, didn't see this file, and it's all over the place
  #We don't have time to reunite everything here....

  echo "Python 3 with matplotlib was not found: the timings are in results/m9_timings.csv, but the figures were not drawn."
  echo "Install them with 'pip install matplotlib' and run: python scripts/plot_m9.py results/m9_timings.csv results/figures"
  exit 0
fi
"$PY" scripts/plot_m9.py results/m9_timings.csv results/figures
