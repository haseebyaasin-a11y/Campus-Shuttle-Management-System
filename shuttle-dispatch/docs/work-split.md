# Work split for two people

Each person owns whole files, so you rarely edit the same file. Everyone must still explain everything.

## Person A: M1, M2, M3 (vehicles, trips, assignment rules)
| File | Job |
|---|---|
| `domain/Vehicle.java` | buses, wear (`Usage`), status |
| `domain/Trip.java` | trips, times, ids |
| `domain/DispatchState.java` | immutable world, "with" copies |
| `domain/Violation.java` | the reasons for refusal |
| `application/DispatchValidator.java` | seats, location, overlap, turnaround, grounded, maintenance check |
| `application/DispatchService.java` | add/assign/unassign/ground/restore/service/endday (A owns this file) |
Tests: `ValidatorTest`, `ServiceTest` (assign/ground/closeDay parts).

## Person B: M4, M5, M6 (maintenance rules, auto-dispatch, saving)
| File | Job |
|---|---|
| `rules/MaintenanceRule.java` | rule tree, 3 visitors, parser |
| `application/AssignmentPolicy.java` | smallest / least-used strategies |
| `storage/DispatchRepository.java` | in-memory + atomic file save, strict load |
Also: the `autoAssign` method and the `commit` method inside `DispatchService` (B writes/reviews them, A merges).
Tests: `RuleTest`, `FileRepositoryTest`, `RandomizedTest`, policy tests in `ServiceTest`.

## Shared
`Cli.java`, `Main.java`, README, UML, requirements-to-test table, video, individual ePortfolios, AI log.

## The only two agreements between the halves
1. A's validator calls B's `LimitCheck.within(rule, usage)` and `MarginExplainer.explain(rule, usage)`.
2. A's service calls B's `DispatchRepository.load()` / `save(state)`.
Agree on these two signatures first and neither person waits for the other.

## Keep both halves understood
- Review each other's pull requests, and write down who reviewed what.
- Each person writes two new tests for the other person's half.
- Before the video, explain your partner's half back to them without looking at the code.
