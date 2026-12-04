# Reference library provenance

SPMF 2.64 source archive downloaded from the official project:
https://www.philippe-fournier-viger.com/spmf/spmf2.64.zip
Official documentation: https://www.philippe-fournier-viger.com/spmf/documentation.php

The official current binary requires Java 25, and the archived 2.64 binary requires
Java 21. To preserve this project's Java 17 environment, the unmodified Apriori,
LCM and EFIM reference sources and their transitive dependencies were compiled
with OpenJDK 17 using --release 17. Only that subset is included in
spmf-reference-java17.jar, which is NOT the full SPMF GUI/CLI jar. Its corresponding
unmodified source files are provided in spmf-reference-source.zip, under GPLv3;
see LICENSE_AGREEMENT_GPL3.txt. No SPMF source was copied into the project's own
miners. The reference package lives only in lib/ and is loaded by reflection.

Official source archive SHA256: e2cf8a342ef19e947341d3705b121349e63adb82c00cd87cf413ebbdea898fd4

Rebuild: extract spmf-reference-source.zip into a temporary directory, then run
(from that directory, with Java 17+):

```bash
javac --release 17 -encoding UTF-8 -sourcepath src -d classes src/ca/pfv/spmf/algorithms/frequentpatterns/apriori/AlgoApriori.java src/ca/pfv/spmf/algorithms/frequentpatterns/lcm/AlgoLCM.java src/ca/pfv/spmf/algorithms/frequentpatterns/efim/AlgoEFIM.java
jar --create --file spmf-reference-java17.jar -C classes . LICENSE_AGREEMENT_GPL3.txt
```

The reference-only distribution is supplied under its original GPLv3 license.
