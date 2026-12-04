# Synthetic (FICTIONAL) dataset — for testing purposes only

**These files contain no real patient data.** The stay identifiers
(`F001`...`F020`), diagnoses, procedures, and prescriptions were built by
hand for this template, solely to:

1. let you validate that your CSV -> transactional dataset conversion
   pipeline (Milestone 1) works correctly on files sharing the same schema
   as the MIMIC-III tables (`HADM_ID`, `ICD9_CODE`, `DRUG`, `DOSE`);
2. give `AllTests` quickly computable reference results (20 fictional
   stays) to check your implementations of Milestones 2 through 4, without
   depending on a network download.

**For your actual project submission, you must use the real MIMIC-III
Clinical Database Demo files**, downloaded from PhysioNet
(https://physionet.org/content/mimiciii-demo/1.4/), not these synthetic
files (see the project statement, Section "Dataset: Hospital Stays").

The ICD-9 codes used (4019, 25000, 5849, 2724, 41401, 486, 5990, 2859,
4280, V4581) are codes from the public ICD-9-CM nomenclature (hypertension,
diabetes, acute kidney failure, hyperlipidemia, coronary artery disease,
pneumonia, urinary tract infection, anemia, heart failure, history of
bypass surgery): these are public nomenclature codes, not personal data.
Their association with the fictional identifiers `F001`...`F020` is
entirely invented.

The per-medication unit-cost convention (external utility, Milestone 4) is
documented in `Fixtures.java` (test side): it too is a deliberate working
assumption, not real billing data.
