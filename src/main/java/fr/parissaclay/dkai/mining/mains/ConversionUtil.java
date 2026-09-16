package fr.parissaclay.dkai.mining.mains;

import fr.parissaclay.dkai.mining.core.Dataset;
import fr.parissaclay.dkai.mining.core.DatasetIO;
import fr.parissaclay.dkai.mining.huim.DrugCostConvention;
import fr.parissaclay.dkai.mining.huim.UtilityDataset;
import fr.parissaclay.dkai.mining.huim.UtilityDatasetIO;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Milestone 1 — conversion of the MIMIC CSV files into a usable transactional
 * format, PERSISTED TO DISK (under {@code data/converted/}), so that the
 * following milestones (Apriori, LCM, HUIM, CP, ...) can directly reuse the
 * conversion result without re-parsing the source CSV files on every run.
 *
 * Each {@code xxx()} method is idempotent: if the converted file already
 * exists on disk, it is simply re-read (fast); otherwise, the conversion is
 * performed once from the source CSV, then persisted. Every Main class in
 * this package calls it, so each one can be run independently AND they all
 * end up reading/writing the same converted files on disk.
 */ 
public final class ConversionUtil {

    public static final Path CONVERTED_DIR = Path.of("data/converted");

    private static final Path DIAGNOSES_DAT = CONVERTED_DIR.resolve("diagnoses.dat");
    private static final Path DIAGNOSES_DICT = CONVERTED_DIR.resolve("diagnoses.dict");
    private static final Path PROCEDURES_DAT = CONVERTED_DIR.resolve("procedures.dat");
    private static final Path PROCEDURES_DICT = CONVERTED_DIR.resolve("procedures.dict");
    private static final Path PRESCRIPTIONS_DAT = CONVERTED_DIR.resolve("prescriptions_utility.dat");
    private static final Path PRESCRIPTIONS_DICT = CONVERTED_DIR.resolve("prescriptions_utility.dict");
    private static final Path PRESCRIPTIONS_FULL_DAT = CONVERTED_DIR.resolve("prescriptions_full.dat");
    private static final Path PRESCRIPTIONS_FULL_DICT = CONVERTED_DIR.resolve("prescriptions_full.dict");

    // Real MIMIC-III Demo tables (lower-case column names, unlike the synthetic CSVs)
    private static final Path MIMIC_DIR = Path.of("data/mimic-iii-clinical-database-demo-1.4");
    private static final Path UTILITIES_CSV = Path.of("data/utilites.csv");
    private static final Path DIAGNOSES_FULL_DAT = CONVERTED_DIR.resolve("diagnoses_full.dat");
    private static final Path DIAGNOSES_FULL_DICT = CONVERTED_DIR.resolve("diagnoses_full.dict");
    private static final Path PROCEDURES_FULL_DAT = CONVERTED_DIR.resolve("procedures_full.dat");
    private static final Path PROCEDURES_FULL_DICT = CONVERTED_DIR.resolve("procedures_full.dict");
    private static final Path MUSHROOMS_DAT = CONVERTED_DIR.resolve("mushrooms.dat");
    private static final Path MUSHROOMS_DICT = CONVERTED_DIR.resolve("mushrooms.dict");

    private ConversionUtil() {
    }

    public static Dataset diagnoses() throws IOException {
        if (Files.exists(DIAGNOSES_DAT) && Files.exists(DIAGNOSES_DICT)) {
            return DatasetIO.readConverted(DIAGNOSES_DAT, DIAGNOSES_DICT);
        }
        Dataset d = DatasetIO.readTransactionalCsv(
                Path.of("data/mimic-iii-clinical-database-demo-1.4/DIAGNOSES_ICD.csv"), "hadm_id", "icd9_code");
        persist(d, DIAGNOSES_DAT, DIAGNOSES_DICT);
        return d;
    }

    /** Real MIMIC-III Demo DIAGNOSES_ICD.csv (same idempotent cache principle as {@link #diagnoses()}). */
    public static Dataset full_diagnoses() throws IOException {
        if (Files.exists(DIAGNOSES_FULL_DAT) && Files.exists(DIAGNOSES_FULL_DICT)) {
            return DatasetIO.readConverted(DIAGNOSES_FULL_DAT, DIAGNOSES_FULL_DICT);
        }
        Dataset d = DatasetIO.readTransactionalCsv(
                MIMIC_DIR.resolve("DIAGNOSES_ICD.csv"), "hadm_id", "icd9_code");
        persist(d, DIAGNOSES_FULL_DAT, DIAGNOSES_FULL_DICT);
        return d;
    }

    /** Real MIMIC-III Demo PROCEDURES_ICD.csv (same idempotent cache principle as {@link #procedures()}). */
    public static Dataset full_procedures() throws IOException {
        if (Files.exists(PROCEDURES_FULL_DAT) && Files.exists(PROCEDURES_FULL_DICT)) {
            return DatasetIO.readConverted(PROCEDURES_FULL_DAT, PROCEDURES_FULL_DICT);
        }
        Dataset d = DatasetIO.readTransactionalCsv(
                MIMIC_DIR.resolve("PROCEDURES_ICD.csv"), "hadm_id", "icd9_code");
        persist(d, PROCEDURES_FULL_DAT, PROCEDURES_FULL_DICT);
        return d;
    }

    /** FIMI mushroom dataset (same idempotent cache principle as {@link #diagnoses()}). */
    public static Dataset mushrooms() throws IOException {
        if (Files.exists(MUSHROOMS_DAT) && Files.exists(MUSHROOMS_DICT)) {
            return DatasetIO.readConverted(MUSHROOMS_DAT, MUSHROOMS_DICT);
        }
        Dataset d = DatasetIO.readFimiDat(Path.of("data/mushroom.dat"));
        persist(d, MUSHROOMS_DAT, MUSHROOMS_DICT);
        return d;
    }

    public static Dataset procedures() throws IOException {
        if (Files.exists(PROCEDURES_DAT) && Files.exists(PROCEDURES_DICT)) {
            return DatasetIO.readConverted(PROCEDURES_DAT, PROCEDURES_DICT);
        }
        Dataset d = DatasetIO.readTransactionalCsv(
                Path.of("data/mimic-iii-clinical-database-demo-1.4/PROCEDURES_ICD.csv"), "hadm_id", "icd9_code");
        persist(d, PROCEDURES_DAT, PROCEDURES_DICT);
        return d;
    }

    /**
     * Path to the persisted FIMI .dat file for diagnoses (ensures persistence
     * beforehand, like {@link #diagnoses()}). Use this to read EXACTLY the
     * same dataset from the chocominer CP component (Milestone 7,
     * {@code cp.choco.ChocominerDeclarativeModel}, which reads a .dat file via
     * {@code DatReader}, not a {@code Dataset} object), so that the comparison
     * with {@code mains.MainMilestone8} (correctness reference) is done on
     * the same transactions. The plain Choco Solver CP component (Milestone
     * 6, {@code cp.choco.ClassicalChocoModel}/{@code DeclarativeChocoModel})
     * does not need this: it reads the {@code Dataset} object returned by
     * {@link #diagnoses()} directly.
     */
    public static Path diagnosesDatFile() throws IOException {
        diagnoses();
        return DIAGNOSES_DAT;
    }

    public static UtilityDataset prescriptions() throws IOException {
        if (Files.exists(PRESCRIPTIONS_DAT) && Files.exists(PRESCRIPTIONS_DICT)) {
            return UtilityDatasetIO.readConverted(PRESCRIPTIONS_DAT, PRESCRIPTIONS_DICT);
        }
        UtilityDataset ud = UtilityDatasetIO.readPrescriptions(
                Path.of("data/mimic-iii-clinical-database-demo-1.4/PRESCRIPTIONS.csv"),
                "hadm_id", "drug", "dose_val_rx", DrugCostConvention.unitCosts());
        Files.createDirectories(CONVERTED_DIR);
        UtilityDatasetIO.writeConverted(ud, PRESCRIPTIONS_DAT, PRESCRIPTIONS_DICT);
        System.out.println("[conversion] wrote " + PRESCRIPTIONS_DAT + " + " + PRESCRIPTIONS_DICT);
        return ud;
    }

    /** Real MIMIC-III Demo PRESCRIPTIONS.csv with the imposed data/utilites.csv (quantity = number of prescription lines). */
    public static UtilityDataset full_prescriptions() throws IOException {
        if (Files.exists(PRESCRIPTIONS_FULL_DAT) && Files.exists(PRESCRIPTIONS_FULL_DICT)) {
            return UtilityDatasetIO.readConverted(PRESCRIPTIONS_FULL_DAT, PRESCRIPTIONS_FULL_DICT);
        }
        UtilityDataset ud = UtilityDatasetIO.readPrescriptions(
                MIMIC_DIR.resolve("PRESCRIPTIONS.csv"),
                "hadm_id", "drug", "dose_val_rx", UtilityDatasetIO.readExternalUtilityByDrug(UTILITIES_CSV));
        Files.createDirectories(CONVERTED_DIR);
        UtilityDatasetIO.writeConverted(ud, PRESCRIPTIONS_FULL_DAT, PRESCRIPTIONS_FULL_DICT);
        System.out.println("[conversion] wrote " + PRESCRIPTIONS_FULL_DAT + " + " + PRESCRIPTIONS_FULL_DICT);
        return ud;
    }

    /** Paths to the persisted files of the full datasets (ensures persistence beforehand), e.g. to feed SPMF. */
    public static Path fullDiagnosesDatFile() throws IOException {
        full_diagnoses();
        return DIAGNOSES_FULL_DAT;
    }

    public static Path fullProceduresDatFile() throws IOException {
        full_procedures();
        return PROCEDURES_FULL_DAT;
    }

    public static Path fullPrescriptionsDatFile() throws IOException {
        full_prescriptions();
        return PRESCRIPTIONS_FULL_DAT;
    }

    public static Path fullPrescriptionsDictFile() throws IOException {
        full_prescriptions();
        return PRESCRIPTIONS_FULL_DICT;
    }

    /** Forces the (re)conversion of the three datasets and persists them to disk. Used by MainMilestone1. */
    public static void convertAll() throws IOException {
        Files.createDirectories(CONVERTED_DIR);

        Dataset diag = DatasetIO.readTransactionalCsv(
                Path.of("data/mimic-iii-clinical-database-demo-1.4/DIAGNOSES_ICD.csv"), "hadm_id", "icd9_code");
        persist(diag, DIAGNOSES_DAT, DIAGNOSES_DICT);

        Dataset proc = DatasetIO.readTransactionalCsv(
                Path.of("data/mimic-iii-clinical-database-demo-1.4/PROCEDURES_ICD.csv"), "hadm_id", "icd9_code");
        persist(proc, PROCEDURES_DAT, PROCEDURES_DICT);

        UtilityDataset presc = UtilityDatasetIO.readPrescriptions(
                Path.of("data/mimic-iii-clinical-database-demo-1.4/PRESCRIPTIONS.csv"),
                "hadm_id", "drug", "dose_val_rx", DrugCostConvention.unitCosts());
        UtilityDatasetIO.writeConverted(presc, PRESCRIPTIONS_DAT, PRESCRIPTIONS_DICT);
        System.out.println("[conversion] wrote " + PRESCRIPTIONS_DAT + " + " + PRESCRIPTIONS_DICT);
    }

    private static void persist(Dataset d, Path datFile, Path dictFile) throws IOException {
        Files.createDirectories(CONVERTED_DIR);
        DatasetIO.writeConverted(d, datFile, dictFile);
        System.out.println("[conversion] wrote " + datFile + " + " + dictFile);
    }
}
