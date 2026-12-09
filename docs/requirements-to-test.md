| ID | Requirement | Test |
|---|---|---|
| R1-R3 | Limits: exactly at limit passes, one over fails; Whichever needs all; nesting | RuleTest |
| R4 | Explainer names every limit and the margin | RuleTest.explainerNamesEveryLimit |
| R5-R6 | Rule text round trip; garbage rejected | RuleTest |
| R7 | Location continuity (first and later trips) | ValidatorTest |
| R8 | Turnaround 10 min: exactly passes, 9 fails; overlap | ValidatorTest |
| R9 | Seats exactly enough passes, one short fails | ValidatorTest |
| R10 | Maintenance boundary and accumulation across trips | ValidatorTest |
| R11 | All violations reported together | ValidatorTest.severalViolationsAreAllReported |
| R12-R13 | Grounded, unknown refs, self-validating records | ValidatorTest |
| R14 | Rejected change leaves memory AND store equal | ServiceTest.rejectedAssignLeavesStateUnchanged |
| R15 | Failed save keeps old state | ServiceTest.failedSaveKeepsMemoryUnchanged |
| R16 | Grounding releases trips | ServiceTest |
| R17 | Two policies, same validator | ServiceTest |
| R18 | Wear accumulates across days; vehicle moves | ServiceTest |
| R19 | Stored data that breaks rules refused at startup | ServiceTest |
| R20-R22 | File round trip; corrupt files rejected; failed atomic move keeps old bytes, no temp file | FileRepositoryTest |
| R23 | 3000 seeded random actions: validator + independent oracle + rejected==unchanged | RandomizedTest |
Gaps to write down: no concurrency tests (single-threaded by design), CLI parsing only lightly tested, no power-loss test.
