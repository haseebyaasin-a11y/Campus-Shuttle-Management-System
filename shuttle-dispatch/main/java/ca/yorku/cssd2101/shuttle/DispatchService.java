package ca.yorku.cssd2101.shuttle;

import ca.yorku.cssd2101.shuttle.Vehicle.Usage;
import ca.yorku.cssd2101.shuttle.Vehicle.VehicleStatus;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Use cases and the single commit point.
 *
 * <p>Every change follows the same four steps: (1) build a candidate state from the current
 * one, (2) validate the candidate, (3) save the candidate, (4) only then make it current.
 * If anything fails, the current state and the stored state are exactly as before.
 *
 * <p>Not thread-safe; one process, one caller at a time.
 */
public final class DispatchService {
    private final DispatchRepository repository;
    private final DispatchValidator validator;
    private DispatchState current;

    /**
     * Loads the stored state and checks it against every rule.
     * @throws IllegalStateException if the store is unreadable, malformed, or breaks a rule
     */
    public DispatchService(DispatchRepository repository, DispatchValidator validator) {
        this.repository = Objects.requireNonNull(repository);
        this.validator = Objects.requireNonNull(validator);
        try {
            DispatchState loaded = repository.load();
            List<Violation> problems = validator.validate(loaded);
            if (!problems.isEmpty()) {
                throw new IllegalStateException("stored data breaks rules: " + problems.get(0).describe());
            }
            this.current = loaded;
        } catch (IOException e) {
            throw new IllegalStateException("cannot load stored data: " + e.getMessage(), e);
        }
    }

    public DispatchState state() { return current; }

    // ---- setup ----

    public EditResult addVehicle(Vehicle vehicle) {
        if (current.vehicle(vehicle.id()).isPresent()) {
            return reject(new Violation.Duplicate("vehicle", vehicle.id()));
        }
        return commit(current.withVehicle(vehicle));
    }

    public EditResult addTrip(Trip trip) {
        if (current.trip(trip.id()).isPresent()) {
            return reject(new Violation.Duplicate("trip", trip.id()));
        }
        return commit(current.withTrip(trip));
    }

    // ---- dispatching ----

    /** Gives the trip to the vehicle if every rule still holds. */
    public EditResult assign(String tripId, String vehicleId) {
        List<Violation> v = new ArrayList<>();
        if (current.trip(tripId).isEmpty()) v.add(new Violation.UnknownTrip(tripId));
        if (current.vehicle(vehicleId).isEmpty()) v.add(new Violation.UnknownVehicle(vehicleId));
        if (!v.isEmpty()) return new EditResult.Rejected(v);
        if (current.vehicleOf(tripId).isPresent()) {
            return reject(new Violation.AlreadyAssigned(tripId, current.vehicleOf(tripId).get()));
        }
        return commit(current.withAssignment(tripId, vehicleId));
    }

    public EditResult unassign(String tripId) {
        if (current.trip(tripId).isEmpty()) return reject(new Violation.UnknownTrip(tripId));
        if (current.vehicleOf(tripId).isEmpty()) return reject(new Violation.NotAssigned(tripId));
        return commit(current.withoutAssignment(tripId));
    }

    /**
     * Greedy dispatch: walk unassigned trips in departure order and give each to the vehicle the
     * policy picks from those that pass every rule. Trips nobody can cover stay unassigned
     * (see {@link DispatchState#unassignedTrips()}). Saved once at the end.
     *
     * <p>Limit: greedy is not guaranteed to cover the maximum number of trips, because an early
     * choice can block a later trip that a different early choice would have allowed.
     */
    public EditResult autoAssign(AssignmentPolicy policy) {
        DispatchState candidate = current;
        for (Trip trip : current.unassignedTrips()) {
            List<Vehicle> feasible = new ArrayList<>();
            for (Vehicle v : candidate.vehicles().values()) {
                if (validator.validate(candidate.withAssignment(trip.id(), v.id())).isEmpty()) feasible.add(v);
            }
            feasible.sort((a, b) -> a.id().compareTo(b.id()));
            if (!feasible.isEmpty()) {
                Vehicle chosen = policy.choose(trip, feasible, candidate);
                candidate = candidate.withAssignment(trip.id(), chosen.id());
            }
        }
        return commit(candidate);
    }

    // ---- vehicle events ----

    /** Vehicle breaks down: grounds it and releases its trips (they become uncovered). */
    public EditResult ground(String vehicleId) {
        Vehicle v = current.vehicle(vehicleId).orElse(null);
        if (v == null) return reject(new Violation.UnknownVehicle(vehicleId));
        DispatchState candidate = current.withVehicle(v.withStatus(VehicleStatus.GROUNDED));
        for (Trip t : current.tripsOf(vehicleId)) candidate = candidate.withoutAssignment(t.id());
        return commit(candidate);
    }

    public EditResult restore(String vehicleId) {
        Vehicle v = current.vehicle(vehicleId).orElse(null);
        if (v == null) return reject(new Violation.UnknownVehicle(vehicleId));
        return commit(current.withVehicle(v.withStatus(VehicleStatus.IN_SERVICE)));
    }

    /** Service was performed: wear resets to zero. */
    public EditResult performMaintenance(String vehicleId) {
        Vehicle v = current.vehicle(vehicleId).orElse(null);
        if (v == null) return reject(new Violation.UnknownVehicle(vehicleId));
        return commit(current.withVehicle(v.withUsage(Usage.ZERO)));
    }

    /**
     * Ends the service day: today's assigned trips are added to each vehicle's wear, each vehicle
     * moves to where its last trip ended, and all of today's trips are cleared.
     */
    public EditResult closeDay() {
        DispatchState candidate = current;
        for (Vehicle v : current.vehicles().values()) {
            candidate = candidate.withVehicle(
                    v.withUsage(current.projectedUsage(v)).withLocation(current.projectedLocation(v)));
        }
        for (Trip t : current.trips().values()) candidate = candidate.withoutTrip(t.id());
        return commit(candidate);
    }

    // ---- the commit point ----

    private EditResult commit(DispatchState candidate) {
        List<Violation> problems = validator.validate(candidate);
        if (!problems.isEmpty()) return new EditResult.Rejected(problems);
        try {
            repository.save(candidate);
        } catch (IOException e) {
            return new EditResult.StorageFailed(e.getMessage());
        }
        current = candidate;           // published only after a successful save
        return new EditResult.Accepted(candidate);
    }

    private static EditResult reject(Violation v) {
        return new EditResult.Rejected(List.of(v));
    }

    /** What the service hands back. Expected business outcomes are values, not exceptions. */
    public sealed interface EditResult {
        /** The change was valid, saved, and is now the current state. */
        record Accepted(DispatchState state) implements EditResult { }

        /** The change broke one or more rules. Nothing was saved or changed. */
        record Rejected(List<Violation> violations) implements EditResult {
            public Rejected { violations = List.copyOf(violations); }
        }

        /** The change was valid but saving failed. The previous state is still current. */
        record StorageFailed(String reason) implements EditResult { }
    }
}
