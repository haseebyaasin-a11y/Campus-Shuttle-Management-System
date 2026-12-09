# Work split for two people

Each person owns whole files where possible, so we rarely edit the same file. Everyone must still be able to explain everything.

All the code is in one package (ca.yorku.cssd2101.shuttle), so the files below are listed without folders.

- **Person A:** Mahad. Milestones M1, M2, M3 (vehicles, trips, and the assignment rules).
- **Person B:** Haseeb. Milestones M4, M5, M6 (maintenance rules, auto-dispatch, and saving).

## Main files (src/main/java)

| File | Owner | What's in it |
|---|---|---|
| Vehicle.java | A | Vehicle, plus the nested Usage and VehicleStatus |
| Trip.java | A | Trip, plus the nested TimeOfDay and Ids |
| DispatchState.java | A | The immutable world, and the "with" copy methods |
| Violation.java | A | Every refusal reason |
| DispatchValidator.java | A | All the dispatch rules (the heart of M3) |
| MaintenanceRule.java | B | The rule tree, plus LimitCheck, MarginExplainer, RuleFormatter, RuleDescriber, RuleParser and the visitor interface |
| AssignmentPolicy.java | B | The strategy, plus SmallestSufficient and LeastUsed |
| DispatchRepository.java | B | The storage interface, plus InMemoryRepository and FileRepository |
| DispatchService.java | Split | See below |
| Cli.java | Split | See below |
| Main.java | B | Chooses and wires up the storage |

## The two shared files

**DispatchService.java** (A owns the file; B edits only the methods listed)

- A: addVehicle, addTrip, assign, unassign, ground, restore, closeDay.
- B: autoAssign, performMaintenance, commit (the build, validate, save, publish step), and the nested EditResult.
- A merges B's changes. Because each person edits different methods, we should rarely collide.

**Cli.java**

- A's commands: vehicle, trip, assign, unassign, ground, restore, endday, vehicles, trips, status.
- B's commands: auto, service, explain, and the show method that prints the Rejected and "Could not save" messages.

## Tests (src/test)

| File | Owner |
|---|---|
| ValidatorTest.java | A |
| Fixtures.java | A |
| RuleTest.java | B |
| FileRepositoryTest.java | B |
| RandomizedTest.java | B |
| ServiceTest.java | Split by test name |

**In ServiceTest.java:**

- A: rejectedAssignLeavesStateUnchanged, acceptedAssignIsPublishedAndStored, unknownIdsAreRejectedTogether, doubleAssignmentIsRejected, duplicateIdsAreRejected, unassignFreesTheTrip, groundingReleasesTripsAsUncovered, closeDayAddsWearMovesVehicleAndClearsTrips, wearFromEarlierDaysCountsTowardTheLimit.
- B: failedSaveKeepsMemoryUnchanged, smallestSufficientPicksSmallestBusThatFits, leastUsedPicksTheFresherBus, bothPoliciesProduceStatesThatPassTheValidator, autoAssignLeavesImpossibleTripsUncovered, startupRejectsStoredStateThatBreaksRules.

## Shared work

README, UML diagram, requirements-to-test table, Javadoc, the video, our individual ePortfolios, and the contribution record.

## The only two agreements between the halves

1. A's validator calls B's LimitCheck.within(rule, usage) and MarginExplainer.explain(rule, usage).
2. A's service calls B's DispatchRepository load() and save(state).

If those two signatures are agreed first, neither person has to wait for the other.

## Keeping both halves understood

- Review each other's work and write down who reviewed what.
- Each person writes two new tests for the other person's half.
- Before the video, explain your partner's half back to them without looking at the code.
