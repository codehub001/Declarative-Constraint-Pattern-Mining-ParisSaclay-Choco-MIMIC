package fr.parissaclay.dkai.mining.mains;

import fr.parissaclay.dkai.mining.bench.SyntheticFimiGenerator;
import fr.parissaclay.dkai.mining.core.Dataset;
import fr.parissaclay.dkai.mining.core.DatasetIO;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Disk persistence for "FIMI-style" benchmark datasets (see
 * {@link SyntheticFimiGenerator} and data/fimi_benchmarks/README_benchmarks.md),
 * the same idempotent principle as {@link ConversionUtil} for the MIMIC
 * datasets: generate + write on the first call, simple re-read afterward.
 *
 * Using a real dataset from the FIMI Repository instead of a synthetic
 * profile is as simple as dropping the downloaded .dat file under the
 * expected name in {@link #BENCHMARK_DIR} (e.g. data/fimi_benchmarks/bench_dense.dat)
 * together with an id-&gt;label .dict file (a simple {@code id\tlabel} per
 * line, see {@link DatasetIO#writeDictionary}): {@link #load} will read it
 * as-is, without regenerating it.
 */
public final class BenchmarkUtil {

    public static final Path BENCHMARK_DIR = Path.of("data/fimi_benchmarks");

    private BenchmarkUtil() {
    }

    public static Dataset load(SyntheticFimiGenerator.Profile profile) throws IOException {
        Path datFile = BENCHMARK_DIR.resolve(profile.name + ".dat");
        Path dictFile = BENCHMARK_DIR.resolve(profile.name + ".dict");
        if (Files.exists(datFile) && Files.exists(dictFile)) {
            return DatasetIO.readConverted(datFile, dictFile);
        }
        Dataset d = SyntheticFimiGenerator.generate(profile);
        Files.createDirectories(BENCHMARK_DIR);
        DatasetIO.writeConverted(d, datFile, dictFile);
        System.out.println("[benchmark] generated and persisted " + datFile + " + " + dictFile);
        return d;
    }

    /**
     * Path to the persisted FIMI .dat file for this profile (ensures
     * persistence beforehand, like {@link #load}). Use this to read
     * EXACTLY the same dataset from the chocominer CP component
     * ({@code cp.choco.MainBenchmarkChoco}, Milestone 7, which reads a .dat file
     * via {@code DatReader}), so that the comparison with
     * {@code mains.MainBenchmark} (correctness reference) is done on the
     * same transactions.
     */
    public static Path datFile(SyntheticFimiGenerator.Profile profile) throws IOException {
        load(profile);
        return BENCHMARK_DIR.resolve(profile.name + ".dat");
    }
}
