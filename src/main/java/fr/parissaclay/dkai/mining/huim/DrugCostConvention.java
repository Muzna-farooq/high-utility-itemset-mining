package fr.parissaclay.dkai.mining.huim;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Milestone 4 — unit cost convention per medication, used by default for the
 * test dataset {@code data/synthetic_mimic/PRESCRIPTIONS.csv}.
 *
 * These values are only a synthetic test fixture, not real medication costs.
 * For the final MIMIC experiment, Section 6 of project.pdf requires the
 * instructor-provided utilites.csv unchanged. Do not invent costs for missing
 * medications. UtilityDatasetIO normalizes fixture keys to lowercase.
 *
 * Centralized here (rather than duplicated in each Main) so that a single
 * definition serves both the persisted conversion (Milestone 1,
 * {@code mains.ConversionUtil}), the Milestone 4 demo
 * ({@code mains.MainMilestone4}), and the tests ({@code Fixtures}, which
 * delegates here).
 */
public final class DrugCostConvention {

    private DrugCostConvention() {
    }

    public static Map<String, Integer> unitCosts() {
        Map<String, Integer> cost = new LinkedHashMap<>();
        cost.put("Lisinopril", 2);
        cost.put("Metformin", 1);
        cost.put("Atorvastatin", 3);
        cost.put("Furosemide", 2);
        cost.put("Aspirin", 1);
        cost.put("Metoprolol", 2);
        cost.put("Heparin", 15);
        return cost;
    }
}
