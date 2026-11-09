<div align="center">

<img src="docs/assets/paris_saclay_logo.svg" alt="Université Paris-Saclay" width="240" />

# From Frequent Pattern Mining to Declarative Constraint-Based Mining
### Case Study: Hospital Care Pathways (MIMIC-III) & Dense Benchmarks

**Université Paris-Saclay · Master 2 Data & Knowledge Engineering / AI (DKAI) · LISN (LaHDAK / DPM Research Context)**  
**Supervised by Prof. Nadjib Lazaar (`lazaar@lisn.fr`, LISN, Université Paris-Saclay)**

[![Timeline](https://img.shields.io/badge/Timeline-Sep%20%E2%80%93%20Nov%202026-purple?style=for-the-badge)](README.md)
[![Université Paris-Saclay](https://img.shields.io/badge/Universit%C3%A9%20Paris--Saclay-M2%20DKAI-63003C?style=for-the-badge)](https://www.universite-paris-saclay.fr/)
[![Java 21](https://img.shields.io/badge/Java-21%20(Temurin)-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)](pom.xml)
[![Choco Solver](https://img.shields.io/badge/Choco--Solver-4.10.18-2563EB?style=for-the-badge)](pom.xml)
[![Chocominer](https://img.shields.io/badge/chocominer--core-3.0.0%20(LISN)-0D9488?style=for-the-badge)](pom.xml)
[![JUnit 5](https://img.shields.io/badge/JUnit-5.10.2-25A162?style=for-the-badge&logo=junit5&logoColor=white)](src/test/java/fr/parissaclay/dkai/mining/cp/ThreeWayCrossValidationTest.java)

[📄 Full Research Report (PDF)](docs/reports/Project_Full_Report.pdf) · [📋 Project Statement (PDF)](docs/reports/Project_Statement.pdf) · [📐 Architecture (HLD & LLD)](#-system-architecture-hld--lld) · [📊 Empirical Benchmarks](#-empirical-results--speedup-analysis)

</div>

---

## 📌 Research Abstract

In clinical data mining and medical-economics decision support, analysts rarely seek *all* frequent associations—they query **constrained patterns** combining minimum support, cardinality bounds, non-redundancy (closedness), domain-specific item presence (e.g., cardiovascular ICD-9 codes `390–459`), and utility thresholds.

This repository investigates a central algorithmic question: **When should an organization extract all frequent itemsets via classical level-wise algorithms (Apriori/LCM/HUIM) and filter post-hoc, versus querying multi-constraint specifications directly via Declarative Constraint Programming (CP)?**

Across **9 structured milestones**, we:
1. Built a zero-overhead `BitSet`-backed transactional engine and exact reference oracle (`NaiveMiner`).
2. Implemented **Apriori** (canonical prefix extension), **LCM** (closure-based condensed representation achieving **46× output compression** at $\alpha=3$), and **Two-Phase HUIM** (Transaction-Weighted Utilization pruning), validating byte-for-byte equivalence against **SPMF 2.67** (`AlgoApriori`, `AlgoLCM`, `AlgoEFIM`) across all 15 benchmark cases.
3. Formulated two declarative CP solvers: a **hand-built Choco Solver 4.10.18** model (Guns et al. boolean reification) and a **global-constraint `chocominer-core 3.0.0`** model (`coverSize`, `coverClosure`, `MinCov` heuristic).
4. Executed a **3-way cross-validation suite** (20 JUnit 5 test cases) and a **child-JVM warmup-isolated benchmark harness** across `DIAGNOSES_ICD` (MIMIC-III Demo) and `mushroom` (FIMI dense benchmark) over 5 nested selectivity scenarios ($S_0 \to S_4$).

> **Key Finding:** While a naive hand-built CP model is slower than generate-and-test in 29/30 cells, global bitset constraints (`chocominer-core`) achieve **3.67×–7.43× speedups** on sparse clinical data (`DIAGNOSES_ICD`, $\alpha=3, S_2\text{–}S_4$) and **>3,500× speedup** on dense data (`mushroom`, $\alpha=813, S_4$: **29.9 ms** vs. **106.5 s**) by pruning non-anti-monotone conjunctions *during* search via constraint propagation.

---

## 👥 Authors & Contributions

| Author | Affiliation | Primary Milestones & Technical Ownership |
| :--- | :--- | :--- |
| **Raphaël Thieffry** | Université Paris-Saclay (M2 DKAI) | **Milestones 1, 2, 4, 5:** `Dataset` BitSet architecture, CSV/FIMI I/O, `NaiveMiner`, `AprioriMiner`, SPMF 2.67 comparison harness & C5 byte-level verification |
| **Muhammad Ameer Qureshi** | Université Paris-Saclay (M2 DKAI) | **Milestones 3, 4:** `ClosureOperator`, `LCMMiner` closed-itemset mining, `HUIMMiner` two-phase TWU pruning & utility discrepancy analysis |
| **Modassir Ali** | Université Paris-Saclay (M2 DKAI) | **Milestones 5, 6, 7:** SPMF 2.67 comparison & validation, `ClassicalChocoModel`, `DeclarativeChocoModel` (Choco 4.10.18 reification & optimized closure), `ChocominerDeclarativeModel` (`chocominer-core 3.0.0`) |
| **Yahia Abusaqer** | Université Paris-Saclay (M2 DKAI) | **Milestones 8, 9:** `GenerateAndTestBaseline`, `ClassicalScenarios` ($S_0\text{–}S_4$), JUnit 5 `ThreeWayCrossValidationTest`, `MainMilestone9Experiments` child-JVM harness & visualization |

*Supervised by **Prof. Nadjib Lazaar** (`lazaar@lisn.fr`) — **LISN (Laboratoire Interdisciplinaire des Sciences du Numérique)**, Université Paris-Saclay. Built on the theoretical foundations of Guns, Nijssen & De Raedt ("Itemset mining: a constraint programming perspective", *Artificial Intelligence Journal*, 2011) and LISN's DPM `chocominer` global-constraint library.*

---

## 📊 Dataset Characterization & Formal Conventions (C1–C5)

We evaluate across clinical **MIMIC-III Clinical Database Demo v1.4** tables and the dense **FIMI `mushroom`** benchmark, computing dataset density as $\text{density}(\mathcal{D}) = \frac{\text{avg transaction size}}{|\mathcal{I}|}$:

| Dataset | Domain | Transactions ($|\mathcal{D}|$) | Distinct Items ($|\mathcal{I}|$) | Avg. Size | Density |
| :--- | :--- | ---: | ---: | ---: | ---: |
| `DIAGNOSES_ICD` | MIMIC-III ICU Stays (ICD-9) | 129 | 581 | 13.65 | 0.0235 |
| `PROCEDURES_ICD` | MIMIC-III ICU Procedures | 113 | 164 | 4.30 | 0.0262 |
| `PRESCRIPTIONS` | MIMIC-III Drug Utility ($U(\mathcal{D})=243,953$) | 122 | 571 | — | — |
| `mushroom` | FIMI Dense Benchmark | 8,124 | 119 | 23.00 | 0.1933 |

All 9 milestones enforce five strict cross-validation conventions: **C1** (absolute integer support $\text{freq}(P) \ge \alpha$), **C2** (integer utility $u(P) \ge \delta$), **C3** (non-empty $|P| \ge 1$), **C4** (global closure wrt $\mathcal{D}$), and **C5** (lexicographically sorted `#SUP:` / `#UTIL:` output for byte-identical `diff` verification).

---

## 🧮 Mathematical & Algorithmic Formulations

### 1. Transactional Representation & Classical Mining (Milestones 1–4)
- **BitSet Cover & Support:** Each transaction $t \in \mathcal{D}$ is stored as a `java.util.BitSet`. Cover computation reduces to bitwise inclusion: $t \in \text{cover}(P) \iff P \setminus t = \emptyset$ (`andNot` on a copy of $P$), with $\text{freq}(P) = |\text{cover}(P)|$.
- **Apriori Canonical Prefix Extension (`AprioriMiner`):** Level $L_k$ is maintained in lexicographic order; candidates are generated once from their unique parent via $\text{child}(P, \alpha) = \{P \cup \{q_k\} \mid \kappa(P, |P|) < q_k \wedge \text{freq}(P') \ge \alpha\}$ with $O(1)$ `HashSet<BitSet>` subset-closure pruning.
- **Closed Itemsets (`ClosureOperator`, `LCMMiner`):**
  $$\text{closure}(P) = \bigcap_{t \in \text{cover}(P)} t, \qquad P \text{ is closed} \iff P = \text{closure}(P)$$
  Since $\text{cover}(\text{closure}(P)) = \text{cover}(P)$, closed itemsets preserve exact frequencies with zero information loss while compressing `DIAGNOSES_ICD` ($\alpha=3$) from **48,853** frequent patterns to **1,061** closed patterns (**0.022 compression ratio / 46× shorter**).
- **High-Utility Itemset Mining (`HUIMMiner`):** Utility $u(P) = \sum_{t \in \text{cover}(P)} \sum_{i \in P} q(i,t)p(i)$ is neither monotone nor anti-monotone. We prune Phase 1 safely using the Transaction-Weighted Utilization upper bound:
  $$u(P) \le \text{TWU}(P) = \sum_{t \in \text{cover}(P)} TU(t), \qquad P \subseteq Q \implies \text{TWU}(Q) \le \text{TWU}(P)$$
  Phase 2 verifies exact utility ($u(P) \ge \delta$). Our empirical analysis also demonstrates why loose TWU bounds cause exponential candidate blowup on long skewed prescriptions compared to EFIM's sub-tree/local utility bounds (20.5 s vs. ~20 ms).

### 2. Declarative Constraint Programming Formulations (Milestones 6–7)

#### A. Hand-Built Choco Solver 4.10.18 (`ClassicalChocoModel` & `DeclarativeChocoModel`)
Following Guns et al., each item $i \in \mathcal{I}$ has a Boolean decision variable $x_i \in \{0,1\}$ ($x_i = 1 \iff i \in P$) and each transaction $t \in \mathcal{D}$ has a reified cover variable $y_t \in \{0,1\}$ ($y_t = 1 \iff P \subseteq t$):
- **Cover Reification:** $y_t = 1 \iff \sum_{i \notin t} x_i = 0$
- **Minimum Frequency (C1) & Non-Emptiness (C3):** $\text{freq} = \sum_{t \in \mathcal{D}} y_t \ge \alpha$ and $\sum_{i \in \mathcal{I}} x_i \ge 1$
- **Optimized Closure Constraint (C4):**
  $$x_i = 1 \iff \sum_{t \ni i} y_t = \text{freq} \quad \forall i \in \mathcal{I}$$
  *(Summing only over transactions containing $i$ and reusing bounded `freq` reduced runtime at $\alpha=10$ from **~100 s** to **0.4 s** — a **250×** model-level optimization.)*

#### B. Global-Constraint `chocominer-core 3.0.0` (`ChocominerDeclarativeModel`)
Replaces explicit $y_t$ variables and $O(|\mathcal{D}|)$ reifications with incremental bitset global propagators:
- `coverSize(database, freq, x)` — maintains $\text{cover}(x)$ incrementally in bitsets
- `coverClosure(database, x)` — enforces global closedness with respect to $\mathcal{D}$ (Convention C4)
- **Search Heuristic:** `MinCov` variable selector with largest-value-first branching.

### 3. Nested Medico-Economic Scenarios ($S_0 \to S_4$)

| Scenario | Constraint Specification | Clinical / Domain Interpretation | Anti-Monotone? |
| :---: | :--- | :--- | :---: |
| **$S_0$** | $\text{freq}(P) \ge \alpha \wedge |P| \ge 1$ | Baseline frequent associations | Yes |
| **$S_1$** | $S_0 \wedge |P| \ge 2$ | Multi-code comorbidity profiles | No (Monotone) |
| **$S_2$** | $S_1 \wedge |P| \le 4$ | Concise physician-readable profiles | Mixed |
| **$S_3$** | $S_2 \wedge (P = \text{closure}(P))$ | Non-redundant closed clinical profiles | Neither |
| **$S_4$** | $S_3 \wedge (P \cap C \neq \emptyset)$ | Profiles with $\ge 1$ cardiovascular ICD-9 code (`390–459`, 84/581 codes) or `item 1` (poisonous, `mushroom`) | Mixed |

---

## 🏗️ System Architecture (HLD & LLD)

### High-Level Design (HLD)

```mermaid
flowchart TB
    subgraph Data["1. Data Ingestion & Preprocessing (Milestone 1)"]
        MIMIC["MIMIC-III Demo CSVs<br/>(DIAGNOSES_ICD, PROCEDURES_ICD, PRESCRIPTIONS)"]
        FIMI["FIMI Benchmarks<br/>(d1_cours.dat, mushroom.dat, bench_*)"]
        CORE["BitSet Dataset Engine<br/>(DatasetIO, UtilityDatasetIO, C5 Writer)"]
    end

    subgraph Classical["2. Classical Mining & Reference Oracles (Milestones 2–5)"]
        AP["AprioriMiner<br/>(Canonical Prefix Extension)"]
        LCM["LCMMiner<br/>(ClosureOperator)"]
        HUIM["HUIMMiner<br/>(2-Phase TWU)"]
        SPMF["SPMF 2.67 Harness<br/>(AlgoApriori, AlgoLCM, AlgoEFIM)"]
    end

    subgraph CP["3. Declarative CP Solvers (Milestones 6–7)"]
        CHOCO["Hand-Built Choco 4.10.18<br/>(Guns et al. Reification)"]
        CMINER["chocominer-core 3.0.0<br/>(coverSize, coverClosure, MinCov)"]
    end

    subgraph Eval["4. Cross-Validation & Benchmark Harness (Milestones 8–9)"]
        TEST["3-Way JUnit 5 Validation<br/>(ThreeWayCrossValidationTest: 20 cases)"]
        HARNESS["MainMilestone9Experiments<br/>(Child-JVM Isolation, 1 Warmup + Median of 5)"]
    end

    MIMIC & FIMI --> CORE
    CORE --> AP & LCM & HUIM & SPMF
    CORE --> CHOCO & CMINER
    AP -->|"GenerateAndTestBaseline (S0–S4)"| TEST
    CHOCO & CMINER --> TEST
    AP & CHOCO & CMINER --> HARNESS
```

### Low-Level Design (LLD): Benchmark & Cross-Validation Execution

```mermaid
sequenceDiagram
    participant Runner as MainMilestone9Experiments
    participant JVM as Isolated Child JVM (per cell)
    participant Classical as GenerateAndTestBaseline (Apriori + Filter)
    participant HandChoco as DeclarativeChocoModel (4.10.18)
    participant ChocoMiner as ChocominerDeclarativeModel (3.0.0)

    loop For each (Dataset, α, Scenario S0..S4)
        Runner->>JVM: Spawn fresh JVM (no JIT/heap bleed, 10-min timeout)
        JVM->>JVM: Pre-load Dataset before timer starts
        loop 1 Warm-up + 5 Measured Runs
            JVM->>Classical: mine(D, α) → filter(S_k) → count kept & rejected
            JVM->>HandChoco: post(C1, C3, C4, S_k) → while(solver.solve())
            JVM->>ChocoMiner: coverSize + coverClosure + S_k → MinCov search
        end
        JVM-->>Runner: Median total_ms, solve_ms, solution_count → CSV
    end
```

---

## 📊 Empirical Results & Speedup Analysis

All experiments ran on **Java 21 (Temurin 21.0.13)**, **Maven 3.9.11**, **Choco Solver 4.10.18**, **chocominer-core 3.0.0** (10-minute timeout, median of 5 runs after 1 discarded JVM warmup).

### 1. Correctness & Reference Equivalence
- **SPMF 2.67 Byte-for-Byte Match:** `15 / 15` cases (`MainMilestone5`) produce byte-identical C5 outputs across Apriori, LCM, and HUIM/EFIM.
- **3-Way Cross-Validation:** `20 / 20` JUnit 5 cases (`ThreeWayCrossValidationTest`, D1 + `DIAGNOSES_ICD` $\alpha \in \{10,5,3\}$, $S_0\text{–}S_4$) return identical solution sets across Classical, Hand-Built Choco, and `chocominer`.

### 2. Selected Timing Highlights (`results/m9_timings.csv` & `results/m9_mushroom.csv`)

| Dataset ($\alpha$) | Scenario | Solutions | Rejected (Classical) | Classical (ms) | Hand-Built Choco (ms) | `chocominer` (ms) | Speedup (`chocominer` vs. Classical) |
| :--- | :---: | ---: | ---: | ---: | ---: | ---: | :---: |
| `DIAGNOSES_ICD` ($\alpha=3$) | $S_0$ | 48,853 | 0 | **610.1** | 400,737.6 | 1,107.3 | 0.55× |
| `DIAGNOSES_ICD` ($\alpha=3$) | $S_2$ | 4,559 | 44,294 (90.7%) | 205.6 | 438,147.8 | **56.0** | **3.67×** (7,822× vs. Hand-Built) |
| `DIAGNOSES_ICD` ($\alpha=3$) | $S_4$ | 518 | 48,335 (98.9%) | 205.9 | 3,751.8 | **27.7** | **7.43×** |
| `mushroom` ($\alpha=813$) | $S_0$ | 574,431 | 0 | 121,900.0 | >10 min | **2,490.0** | **48.96×** |
| `mushroom` ($\alpha=813$) | $S_2$ | 21,506 | 552,925 (96.3%) | 105,600.0 | >10 min | **376.7** | **280.3×** |
| `mushroom` ($\alpha=813$) | $S_4$ | 29 | 574,402 (99.99%) | 106,500.0 | >10 min | **29.9** | **3,561.9×** |

### Why Constraint Propagation Wins
In `GenerateAndTestBaseline`, only frequency is anti-monotone—non-anti-monotone constraints ($|P| \ge 2$, $P = \text{closure}(P)$, $P \cap C \neq \emptyset$) can only be checked *after* enumerating up to 574,431 candidates. In `chocominer`, **global bitset propagators** prune domains simultaneously during depth-first search (e.g., $P \cap \{1\} \neq \emptyset$ restricts the search at the root to the 3,916 transactions containing item 1).

---

## 📚 Additional Constraint Programming Foundations (`docs/reports/`)

- **[TD1_Report.docx](docs/reports/TD1_Report.docx):** Choco-Solver 5.0.1 CSP formulations & complexity analysis for `SEND + MORE = MONEY` (4 nodes with carry propagation), `N-Queens` ($N=4,8,12$), a **5-version Golomb Ruler optimization study** (pairwise $\neq$ $\to$ global `allDifferent` $\to$ symmetry breaking $\to$ redundant quadratic bounds $\to$ `inputOrderLB`, solving $m=10$ optimum $L=55$), and `Sudoku`.
- **[TD2_Full_Report.docx](docs/reports/TD2_Full_Report.docx):** University Timetabling CSP ($N = \langle X, D, C \rangle$, $K_6$ constraint graph) and step-by-step **AC-3 Arc Consistency** trace.

---

## ⚙️ Setup & Reproducibility

### Prerequisites
- **Java 17+** (tested on **OpenJDK / Temurin 21**)
- **Maven 3.9+** (for Choco Solver 4.10.18, `chocominer-core` 3.0.0, and JUnit 5)
- **Python 3 + `matplotlib`** (optional, for regenerating benchmark plots)

### 1. Zero-Dependency Build & Core Verification (`AllTests`)
```bash
./build.sh
```
Compiles `core`, `apriori`, `lcm`, `huim`, `cp`, `spmf`, and `mains` with `javac` and runs `AllTests`.

### 2. Full Maven Build & 3-Way Cross-Validation (JUnit 5)
```bash
mvn test
```
Executes `ThreeWayCrossValidationTest` verifying exact set equality across Classical, Hand-Built Choco, and `chocominer` on all 20 test cases.

### 3. Reproduce Milestone 9 Benchmarks & Plots
```bash
./run_experiments.sh                          # Full protocol (DIAGNOSES_ICD + mushroom)
./run_experiments.sh --datasets diagnoses     # Fast clinical subset
python scripts/plot_m9.py results/m9_timings.csv results/figures
```
