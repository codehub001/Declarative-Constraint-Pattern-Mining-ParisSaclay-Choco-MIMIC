package fr.parissaclay.dkai.mining.cp.choco;

// Requires the cp.choco sub-package compiled with Maven (see run_experiments.sh).

import fr.parissaclay.dkai.mining.core.Dataset;
import fr.parissaclay.dkai.mining.core.DatasetIO;
import fr.parissaclay.dkai.mining.core.NaiveMiner;
import fr.parissaclay.dkai.mining.cp.ClassicalScenarios;
import fr.parissaclay.dkai.mining.cp.GenerateAndTestBaseline;
import fr.parissaclay.dkai.mining.mains.ConversionUtil;
import org.chocosolver.mining.patterns.io.TransactionFiles;
import org.chocosolver.mining.patterns.io.TransactionalDatabase;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Milestone 9 — comparative experimental study: for each scenario S0-S4 (see
 * {@link ClassicalScenarios}), the classical approach (generate-then-test, Milestone 8),
 * the hand-built Choco Solver model (Milestone 6) and chocominer (Milestone 7) are timed on
 * DIAGNOSES_ICD (alpha in {10, 5, 3}, C = cardiovascular codes 390-459) and on mushroom
 * (alpha in {2438, 1625, 813}, C = {item 1}: the class item whose frequency is the 3,916 given by
 * the statement, which calls it item 2 -- see {@link #load}), with the project statement's protocol.
 *
 * <p><b>Protocol.</b> Every (approach, dataset, alpha, scenario) cell runs in its OWN child JVM
 * (a fresh JVM per cell: no leftover load from a previous run, an out-of-memory error stays
 * contained, and a run over the 10-minute limit is simply killed). Inside the child, the
 * cell is run {@code reps + 1} times in a row; the FIRST run is discarded (JVM warm-up) and
 * the MEDIAN of the other {@code reps} (default 5) is reported. A run that exceeds 10
 * minutes is reported as {@code timeout} and not repeated. Datasets are loaded before the
 * timer starts, for all three approaches.</p>
 *
 * <p><b>What is timed.</b> {@code median_total_ms} is the wall-clock time of the whole call:
 * for the classical approach Apriori plus post-filtering, for the two CP approaches the
 * model construction plus the enumeration of all solutions. {@code median_solve_ms} is the
 * time reported by the approach itself (for the CP approaches: the enumeration only, which
 * excludes model construction). Both are written so that nothing is hidden.</p>
 *
 * <p>Output: {@code results/m9_timings.csv} (one row per cell, flushed after each cell).
 * Options: {@code --datasets diagnoses,mushroom}, {@code --alphas 10,5,3} (overrides the
 * statement's alphas for the selected datasets, e.g. for a quick test), {@code --reps 5},
 * {@code --out file.csv}, {@code --child-xmx 4g}.</p>
 *
 * <p>This does not replace the rigorous equality check of Milestone 8
 * ({@code ThreeWayCrossValidationTest}); it only prints a warning when the number of
 * solutions of the three approaches differs for a cell.</p>
 */
public final class MainMilestone9Experiments {

    private static final String[] APPROACHES = {"classical", "handbuilt", "chocominer"};
    private static final long TIMEOUT_MILLIS = 10 * 60 * 1000L;
    /** The CP models stop themselves at TIMEOUT_MILLIS of solving; this covers model construction on top. */
    private static final long CP_GRACE_MILLIS = 60 * 1000L;
    private static final Path MUSHROOM_DAT = Path.of("data/mushroom.dat");

    private MainMilestone9Experiments() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && args[0].equals("--worker")) {
            worker(args);
        } else {
            orchestrate(args);
        }
    }

    // ------------------------------------------------------------------
    // Parent: runs every cell in a child JVM and writes the CSV
    // ------------------------------------------------------------------

    private static void orchestrate(String[] args) throws Exception {
        List<String> datasets = List.of("diagnoses", "mushroom");
        int[] alphaOverride = null;
        int reps = 5;
        Path out = Path.of("results", "m9_timings.csv");
        String childXmx = null;
        int[] scenarioFilter = null;
        List<String> approachFilter = List.of(APPROACHES);
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--datasets" -> datasets = List.of(args[++i].split(","));
                case "--alphas" -> alphaOverride = parseInts(args[++i]);
                case "--reps" -> reps = Integer.parseInt(args[++i]);
                case "--out" -> out = Path.of(args[++i]);
                case "--child-xmx" -> childXmx = args[++i];
                case "--scenarios" -> scenarioFilter = parseInts(args[++i]);
                case "--approaches" -> approachFilter = List.of(args[++i].split(","));
                default -> throw new IllegalArgumentException("Unknown option: " + args[i]);
            }
        }
        if (reps < 1) throw new IllegalArgumentException("--reps must be >= 1");

        Files.createDirectories(out.toAbsolutePath().getParent());
        System.out.println("=== Milestone 9 --- classical vs hand-built Choco vs chocominer ===");
        System.out.printf("%d measured run(s) per cell after 1 discarded warm-up run, median reported; limit 10 min per run.%n", reps);

        try (BufferedWriter csv = Files.newBufferedWriter(out)) {
            csv.write("dataset,alpha,scenario,approach,status,measured_runs,median_total_ms,median_solve_ms,solutions,rejected");
            csv.newLine();
            for (String dataset : datasets) {
                if (dataset.equals("mushroom") && !Files.exists(MUSHROOM_DAT)) {
                    System.out.println();
                    System.out.println("[skipped] mushroom: " + MUSHROOM_DAT + " not found. Download mushroom.dat from");
                    System.out.println("          https://fimi.uantwerpen.be/data/ into data/ and rerun.");
                    continue;
                }
                int[] alphas = alphaOverride != null ? alphaOverride : defaultAlphas(dataset);
                for (int alpha : alphas) {
                    for (int s = 0; s < ClassicalScenarios.NB_SCENARIOS; s++) {
                        if (scenarioFilter != null && !contains(scenarioFilter, s)) continue;
                        Cell[] cells = new Cell[APPROACHES.length];
                        for (int a = 0; a < APPROACHES.length; a++) {
                            if (!approachFilter.contains(APPROACHES[a])) {
                                cells[a] = new Cell("skipped", 0, Double.NaN, Double.NaN, -1, -1);
                                continue;
                            }
                            cells[a] = runCell(APPROACHES[a], dataset, alpha, s, reps, childXmx);
                            csv.write(cells[a].csvRow(dataset, alpha, s, APPROACHES[a]));
                            csv.newLine();
                            csv.flush();
                        }
                        report(dataset, alpha, s, cells);
                    }
                }
            }
        }
        System.out.println();
        System.out.println("Timings written to " + out + ".");
    }

    private static int[] defaultAlphas(String dataset) {
        return switch (dataset) {
            case "diagnoses" -> new int[]{10, 5, 3};
            case "mushroom" -> new int[]{2438, 1625, 813};
            default -> throw new IllegalArgumentException("Unknown dataset: " + dataset);
        };
    }

    private static boolean contains(int[] values, int x) {
        for (int v : values) if (v == x) return true;
        return false;
    }

    private static int[] parseInts(String csv) {
        String[] parts = csv.split(",");
        int[] values = new int[parts.length];
        for (int i = 0; i < parts.length; i++) values[i] = Integer.parseInt(parts[i].trim());
        return values;
    }

    private record Cell(String status, int measuredRuns, double medianTotalMs, double medianSolveMs,
                        long solutions, long rejected) {

        String csvRow(String dataset, int alpha, int scenario, String approach) {
            boolean ok = status.equals("ok");
            return String.format(Locale.ROOT, "%s,%d,S%d,%s,%s,%d,%s,%s,%s,%s",
                    dataset, alpha, scenario, approach, status, measuredRuns,
                    ok ? String.format(Locale.ROOT, "%.3f", medianTotalMs) : "",
                    ok ? String.format(Locale.ROOT, "%.3f", medianSolveMs) : "",
                    ok ? Long.toString(solutions) : "",
                    ok && rejected >= 0 ? Long.toString(rejected) : "");
        }

        String shortText() {
            if (status.equals("timeout")) return "> 10 min";
            if (!status.equals("ok")) return status.toUpperCase(Locale.ROOT);
            return String.format(Locale.ROOT, "%.1f ms", medianTotalMs);
        }
    }

    /** Runs one cell in a child JVM and parses its REP lines. */
    private static Cell runCell(String approach, String dataset, int alpha, int scenario, int reps,
                                String childXmx) throws Exception {
        int runs = reps + 1; // first run discarded
        List<String> cmd = new ArrayList<>();
        cmd.add(Path.of(System.getProperty("java.home"), "bin", "java").toString());
        if (childXmx != null) cmd.add("-Xmx" + childXmx);
        cmd.addAll(List.of("-cp", System.getProperty("java.class.path"),
                MainMilestone9Experiments.class.getName(), "--worker", approach, dataset,
                Integer.toString(alpha), Integer.toString(scenario), Integer.toString(runs)));

        Process process = new ProcessBuilder(cmd).redirectError(ProcessBuilder.Redirect.INHERIT).start();
        BlockingQueue<String> lines = new LinkedBlockingQueue<>();
        Thread reader = new Thread(() -> {
            try (BufferedReader br = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = br.readLine()) != null) lines.add(line);
            } catch (IOException ignored) {
                // the process was killed
            }
            lines.add("EOF");
        });
        reader.setDaemon(true);
        reader.start();

        long perRunLimit = TIMEOUT_MILLIS + (approach.equals("classical") ? 0 : CP_GRACE_MILLIS);
        List<double[]> measured = new ArrayList<>(); // {total, solve}
        long solutions = -1;
        long rejected = -1;
        String status = "ok";
        int collected = 0;
        while (collected < runs) {
            String line = lines.poll(perRunLimit, TimeUnit.MILLISECONDS);
            if (line == null) {
                status = "timeout";
                break;
            }
            if (line.equals("EOF")) {
                status = "error"; // the child ended before delivering every run (e.g. out of memory)
                break;
            }
            if (!line.startsWith("REP ")) continue; // ignore other child output
            String[] f = line.split(" ");
            collected++;
            if (Boolean.parseBoolean(f[5])) {
                status = "timeout";
                break;
            }
            if (collected > 1) { // the first run is the discarded warm-up
                measured.add(new double[]{Double.parseDouble(f[1]), Double.parseDouble(f[2])});
            }
            solutions = Long.parseLong(f[3]);
            rejected = Long.parseLong(f[4]);
        }
        process.destroyForcibly();
        process.waitFor();

        if (!status.equals("ok")) {
            return new Cell(status, measured.size(), Double.NaN, Double.NaN, -1, -1);
        }
        return new Cell("ok", measured.size(), median(measured, 0), median(measured, 1), solutions, rejected);
    }

    private static double median(List<double[]> runs, int column) {
        List<Double> values = new ArrayList<>();
        for (double[] r : runs) values.add(r[column]);
        Collections.sort(values);
        int n = values.size();
        return n % 2 == 1 ? values.get(n / 2) : (values.get(n / 2 - 1) + values.get(n / 2)) / 2.0;
    }

    private static void report(String dataset, int alpha, int scenario, Cell[] cells) {
        StringBuilder sb = new StringBuilder(String.format("%-10s alpha=%-5d S%d", dataset, alpha, scenario));
        for (int a = 0; a < APPROACHES.length; a++) {
            sb.append(String.format(" | %s %-10s", APPROACHES[a], cells[a].shortText()));
        }
        Cell classical = cells[0];
        if (classical.status.equals("ok")) {
            sb.append(String.format(" | classical: %d solutions, %d rejected", classical.solutions, classical.rejected));
        }
        System.out.println(sb);
        for (int a = 1; a < APPROACHES.length; a++) {
            if (classical.status.equals("ok") && cells[a].status.equals("ok")
                    && classical.solutions != cells[a].solutions) {
                System.out.printf("  WARNING: %s returned %d solutions, classical %d --- run ThreeWayCrossValidationTest%n",
                        APPROACHES[a], cells[a].solutions, classical.solutions);
            }
        }
    }

    // ------------------------------------------------------------------
    // Child: runs one cell several times and prints one REP line per run
    // ------------------------------------------------------------------

    private static final class Loaded {
        Dataset d;
        BitSet c;
        Path dat;
    }

    private static Loaded load(String dataset, boolean needDat) throws IOException {
        Loaded l = new Loaded();
        switch (dataset) {
            case "diagnoses" -> {
                l.d = ConversionUtil.full_diagnoses(); // real MIMIC-III Demo DIAGNOSES_ICD
                l.c = ClassicalScenarios.cardiovascularItems(l.d);
                if (needDat) l.dat = ConversionUtil.fullDiagnosesDatFile();
            }
            case "mushroom" -> {
                l.d = DatasetIO.readFimiDat(MUSHROOM_DAT);
                // The statement says "C = {2}, item 2 = poisonous, frequency 3,916", but in the FIMI
                // mushroom.dat the item with frequency 3,916 is item 1 (item 2 has frequency 4,208). The
                // team chose to follow the frequency given in the statement, hence item 1; the check below
                // makes the run fail if a file does not have that property.
                l.c = new BitSet();
                int poisonous = indexOf(l.d, "1");
                l.c.set(poisonous);
                BitSet single = new BitSet();
                single.set(poisonous);
                int frequency = NaiveMiner.freq(l.d, single);
                if (frequency != 3916) {
                    throw new IllegalStateException("mushroom item 1 has frequency " + frequency
                            + ", expected 3916 (the class item of the statement): check data/mushroom.dat");
                }
                if (needDat) {
                    // chocominer reads a .dat whose tokens follow the Dataset indices (raw token = index + 1)
                    l.dat = ConversionUtil.CONVERTED_DIR.resolve("mushroom_dense.dat");
                    Files.createDirectories(l.dat.getParent());
                    DatasetIO.writeFimiDat(l.d, l.dat);
                }
            }
            default -> throw new IllegalArgumentException("Unknown dataset: " + dataset);
        }
        return l;
    }

    private static void worker(String[] a) throws Exception {
        String approach = a[1];
        String dataset = a[2];
        int alpha = Integer.parseInt(a[3]);
        int scenario = Integer.parseInt(a[4]);
        int runs = Integer.parseInt(a[5]);

        boolean chocominer = approach.equals("chocominer");
        Loaded l = load(dataset, chocominer);

        for (int r = 0; r < runs; r++) {
            // Loaded before the timer starts, and reloaded for every run so that no state is shared between runs.
            TransactionalDatabase db = chocominer ? TransactionFiles.readItems(l.dat.toString()) : null;
            long solutions;
            long rejected = -1;
            boolean timedOut = false;
            double solveMs;
            long start = System.nanoTime();
            switch (approach) {
                case "classical" -> {
                    GenerateAndTestBaseline.Result res = GenerateAndTestBaseline.run(
                            l.d, alpha, ClassicalScenarios.constraints(l.d, l.c, scenario));
                    solutions = res.solutions.size();
                    rejected = res.nbGeneratedThenRejected;
                    solveMs = res.elapsedMillis();
                }
                case "handbuilt" -> {
                    ClassicalChocoModel.Outcome o = DeclarativeChocoModel.mineWithOutcome(
                            l.d, alpha, handBuiltOptions(scenario, l.c));
                    solutions = o.solutions.size();
                    timedOut = o.timedOut;
                    solveMs = o.elapsedMillis();
                }
                case "chocominer" -> {
                    ClassicalChocoModel.Outcome o = ChocominerDeclarativeModel.mineWithOutcome(
                            db, alpha, chocominerOptions(scenario, l.c));
                    solutions = o.solutions.size();
                    timedOut = o.timedOut;
                    solveMs = o.elapsedMillis();
                }
                default -> throw new IllegalArgumentException("Unknown approach: " + approach);
            }
            double totalMs = (System.nanoTime() - start) / 1_000_000.0;
            System.out.println(String.format(Locale.ROOT, "REP %.3f %.3f %d %d %b",
                    totalMs, solveMs, solutions, rejected, timedOut));
            System.out.flush();
            if (timedOut) return;
        }
    }

    private static DeclarativeChocoModel.Options handBuiltOptions(int scenario, BitSet c) {
        DeclarativeChocoModel.Options o = new DeclarativeChocoModel.Options();
        o.timeLimitMillis = TIMEOUT_MILLIS;
        o.closed = scenario >= 3;
        if (scenario >= 1) o.sizeMin = ClassicalScenarios.SIZE_MIN;
        if (scenario >= 2) o.sizeMax = ClassicalScenarios.SIZE_MAX;
        if (scenario >= 4) o.mustContainAnyOf = c;
        return o;
    }

    private static ChocominerDeclarativeModel.Options chocominerOptions(int scenario, BitSet c) {
        ChocominerDeclarativeModel.Options o = new ChocominerDeclarativeModel.Options();
        o.timeLimitMillis = TIMEOUT_MILLIS;
        o.closed = scenario >= 3;
        if (scenario >= 1) o.sizeMin = ClassicalScenarios.SIZE_MIN;
        if (scenario >= 2) o.sizeMax = ClassicalScenarios.SIZE_MAX;
        if (scenario >= 4) o.mustContainAnyOf = c;
        return o;
    }

    private static int indexOf(Dataset d, String label) {
        for (int i = 0; i < d.nbItems(); i++) {
            if (d.label(i).equals(label)) return i;
        }
        throw new IllegalArgumentException("Unknown item: " + label);
    }
}
