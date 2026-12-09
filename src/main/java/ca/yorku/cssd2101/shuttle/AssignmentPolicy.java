package ca.yorku.cssd2101.shuttle;

import java.util.Comparator;
import java.util.List;

/** Strategy: which of the vehicles that already pass every rule should cover this trip? */
public interface AssignmentPolicy {
    /**
     * Picks one vehicle for a trip.
     *
     * @param trip     the trip to cover
     * @param feasible non-empty list of vehicles that pass validation for this trip, ordered by id
     * @param state    the state the choice is made in
     * @return one element of {@code feasible}; ties must be broken deterministically (by id)
     */
    Vehicle choose(Trip trip, List<Vehicle> feasible, DispatchState state);

    /**
     * Names the policy.
     *
     * @return a short name for this policy, shown to the user
     */
    String name();

    /** Keeps big buses free for big trips: fewest seats that fit, then lowest id. */
    public static final class SmallestSufficient implements AssignmentPolicy {
        @Override public Vehicle choose(Trip trip, List<Vehicle> feasible, DispatchState state) {
            return feasible.stream()
                    .min(Comparator.comparingInt(Vehicle::seats).thenComparing(Vehicle::id)).orElseThrow();
        }
        @Override public String name() { return "smallest-sufficient"; }
    }

    /** Spreads wear: the vehicle with the fewest projected minutes, then lowest id. */
    public static final class LeastUsed implements AssignmentPolicy {
        @Override public Vehicle choose(Trip trip, List<Vehicle> feasible, DispatchState state) {
            return feasible.stream()
                    .min(Comparator.comparingInt((Vehicle v) -> state.projectedUsage(v).minutes())
                            .thenComparing(Vehicle::id)).orElseThrow();
        }
        @Override public String name() { return "least-used"; }
    }
}
