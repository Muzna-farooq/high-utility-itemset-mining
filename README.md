# High-Utility Itemset Mining

Java implementation of high-utility itemset mining and complete-output validation against SPMF. This public subset packages my Milestone 4 and 5 contributions from a group project completed during the M2 Data, Knowledge and Hybrid Artificial Intelligence programme at Université Paris-Saclay.

## Contribution and attribution

My contribution focused on HUIM, prescription preprocessing, reference comparisons and validation. Shared group/course infrastructure is included where required: Dataset, DatasetIO, NaiveMiner, output utilities, Apriori and the closure-based miner. These dependencies are not presented as my individual work. Package names are retained from the original project.

The original course assignment, group report, hospital records, supplied real-data cost table and private Git history are not distributed. The examples below use synthetic fixtures only.

## Implementation

- Singleton transaction-weighted utility (TWU) filtering.
- Utility lists with remaining-utility bounds and recursive joins.
- Prescription-row quantities per admission, with trimmed/lowercase medication names; quantities are not doses.
- Explicit rejection of missing costs and negative utilities.
- Complete itemset and support/utility comparisons with separate SPMF Apriori, LCM and EFIM implementations.
- One warm-up followed by five measured repetitions; median times and alternating execution order.

The closed-pattern miner is an Apriori-plus-closure baseline, not a direct optimized LCM implementation. TWU and remaining-utility pruning assume nonnegative quantities and costs. Synthetic costs have no clinical interpretation.

## Requirements

Install a Java JDK 17 or newer, with both `java` and `javac` available. No Maven download is required. The reference-only SPMF source subset and compiled jar are included with their provenance and GPLv3 license under `lib/`.

## Run on Windows PowerShell

Open a terminal in this repository folder:

```powershell
powershell -ExecutionPolicy Bypass -File .\run.ps1
```

This policy option applies to that script invocation. Alternatively, compile and run manually:

```powershell
New-Item -ItemType Directory -Force out/classes | Out-Null
$sources = Get-ChildItem src/main/java,src/test/java -Recurse -Filter *.java | ForEach-Object { $_.FullName }
javac --release 17 -encoding UTF-8 -d out/classes $sources
java -cp out/classes fr.parissaclay.dkai.mining.HUIMValidation
java -cp out/classes fr.parissaclay.dkai.mining.SPMFHarnessValidation
java -cp out/classes fr.parissaclay.dkai.mining.mains.MainMilestone4
java -cp out/classes fr.parissaclay.dkai.mining.mains.MainMilestone5
```

Stop if compilation fails before running Java classes.

## Run on Linux or macOS

```bash
bash build.sh
```

## Expected results

| Check | Expected result |
|---|---|
| HUIMValidation | 511 exhaustive comparisons pass |
| SPMFHarnessValidation | 45,153 checks pass |
| Synthetic HUIM, delta 20 | 11 patterns |
| Synthetic HUIM, delta 40 | 4 patterns |
| Synthetic HUIM, delta 60 | 0 patterns |
| Public SPMF suite | 8 complete-output comparisons match |

This public suite runs D1-style toy transactions, synthetic diagnoses, synthetic prescriptions and a support-boundary fixture. `MainMilestone5` has been adapted to run without the original real-data files or MainMilestone2.

The original group experiment matched 39 configurations including real-data scenarios. Those 39 configurations cannot all be reproduced from this synthetic-only distribution. A discrepancy with the assignment's real-data reference counts remained unresolved; reference agreement alone does not establish matching input conventions or full-database scalability.

## Outputs

Generated files go to `results/`, including comparison.csv, environment.txt, item dictionaries, exported inputs, canonical own/reference outputs and difference files. Successful comparisons have empty `.diff.txt` files. Build files and generated results are ignored by Git. A measured example is retained under `examples/`; timings vary by machine.

Comparable API times include reading, mining and output writing on both sides. Input preparation and final comparison are outside the timers. Own mining-only times are supplementary and must not be directly compared with reference API times. These small fixtures do not establish a universal speed advantage; peak memory is not measured.

## Third-party reference library

See `lib/SPMF_PROVENANCE.md`, `lib/LICENSE_AGREEMENT_GPL3.txt` and `lib/spmf-reference-source.zip`. Keep those notices and corresponding source alongside the distributed reference jar. The jar is a reference-only subset, not the complete SPMF GUI/CLI application. No new blanket license is asserted for the original group/course code.
