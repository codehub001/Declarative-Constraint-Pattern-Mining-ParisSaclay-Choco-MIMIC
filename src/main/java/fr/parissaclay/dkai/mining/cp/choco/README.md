# cp.choco — constraint programming (Milestones 6-7)

This sub-package covers the two milestones dedicated to constraint
programming (Section "Project roadmap" of the project statement, Milestones 6-7):

- **Milestone 6 — "raw" Choco Solver** (`org.choco-solver:choco-solver`
  only): `ClassicalChocoModel.java` (frequency + closure,
  familiarization) and `DeclarativeChocoModel.java` (same constraints
  combined "by hand", optional advanced part). Model based on
  reification (variables x_i/y_t), see their Javadoc for the full detail
  of the model to build.
- **Milestone 7 — chocominer** (`fr.upsaclay.lisn:chocominer-core`, v3):
  `ChocominerDeclarativeModel.java`, the multi-constraint declarative mining
  requested by the project statement, this time via chocominer's dedicated
  global constraints rather than manual recoding.

## Compiling

This sub-package needs Maven and network access to Maven Central (both
dependencies are already declared in the `pom.xml` at the repository root,
coordinates included — you don't need to look them up):

```bash
mvn -q compile
```

It is **not** compiled by `./build.sh` (which does not depend on any
external library, see the README at the repository root).

## Where the TODOs are

All method signatures are already in place (including the necessary
Choco Solver/chocominer imports); method bodies marked
`// TODO` are for you to complete, exactly as for the rest of the
project. The file `ChocominerDeclarativeModel.java` contains a reminder at
the top of the file: if getting familiar with the chocominer repository leads
you to class or method names different from the ones already imported (the
API may evolve), fix the imports accordingly.

## Validation

Each Main in this sub-package (`MainMilestone6Choco`, `MainMilestone6MultiConstraintsChoco`,
`MainMilestone7Choco`, `MainBenchmarkChoco`) states in its Javadoc which pure
Java reference to compare its output against (`mains.MainMilestone6`, `mains.MainMilestone8`,
...): this is the cross-correctness test requested by the project statement for Milestones
6-8, to be documented in your report (how you verified it, not
just "it seems to match").
