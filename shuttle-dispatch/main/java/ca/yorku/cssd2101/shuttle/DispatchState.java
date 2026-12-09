package ca.yorku.cssd2101.shuttle;

import ca.yorku.cssd2101.shuttle.Vehicle.Usage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * The whole world at one moment: vehicles, trips and which vehicle covers which trip.
 *
 * <p>Immutable. Every with... method returns a new state and leaves this one untouched, so
 * "a rejected change leaves the state unchanged" is true by construction. This class checks
 * only its own shape; the dispatch rules live in the validator.
 */
public final class DispatchState {
    private final Map<String, Vehicle> vehicles;
    private final Map<String, Trip> trips;
    private final Map<String, String> assignments;   // tripId -> vehicleId

    private DispatchState(Map<String, Vehicle> v, Map<String, Trip> t, Map<String, String> a) {
        this.vehicles = Collections.unmodifiableMap(new LinkedHashMap<>(v));
        this.trips = Collections.unmodifiableMap(new LinkedHashMap<>(t));
        this.assignments = Collections.unmodifiableMap(new LinkedHashMap<>(a));
    }

    public static DispatchState empty() {
        return new DispatchState(Map.of(), Map.of(), Map.of());
    }

    // ---- copies with one change ----

    /** Adds the vehicle, or replaces the one with the same id (keeping its position). */
    public DispatchState withVehicle(Vehicle vehicle) {
        Map<String, Vehicle> copy = new LinkedHashMap<>(vehicles);
        copy.put(Objects.requireNonNull(vehicle).id(), vehicle);
        return new DispatchState(copy, trips, assignments);
    }

    public DispatchState withTrip(Trip trip) {
        Map<String, Trip> copy = new LinkedHashMap<>(trips);
        copy.put(Objects.requireNonNull(trip).id(), trip);
        return new DispatchState(vehicles, copy, assignments);
    }

    /** Records the assignment without checking any rule (the validator does that). */
    public DispatchState withAssignment(String tripId, String vehicleId) {
        Map<String, String> copy = new LinkedHashMap<>(assignments);
        copy.put(tripId, vehicleId);
        return new DispatchState(vehicles, trips, copy);
    }

    public DispatchState withoutAssignment(String tripId) {
        Map<String, String> copy = new LinkedHashMap<>(assignments);
        copy.remove(tripId);
        return new DispatchState(vehicles, trips, copy);
    }

    /** Removes the trip and its assignment. */
    public DispatchState withoutTrip(String tripId) {
        Map<String, Trip> t = new LinkedHashMap<>(trips);
        t.remove(tripId);
        Map<String, String> a = new LinkedHashMap<>(assignments);
        a.remove(tripId);
        return new DispatchState(vehicles, t, a);
    }

    // ---- queries ----

    public Map<String, Vehicle> vehicles() { return vehicles; }
    public Map<String, Trip> trips() { return trips; }
    public Map<String, String> assignments() { return assignments; }

    public Optional<Vehicle> vehicle(String id) { return Optional.ofNullable(vehicles.get(id)); }
    public Optional<Trip> trip(String id) { return Optional.ofNullable(trips.get(id)); }
    public Optional<String> vehicleOf(String tripId) { return Optional.ofNullable(assignments.get(tripId)); }

    /** @return the vehicle's existing trips ordered by departure time, then id (detached list) */
    public List<Trip> tripsOf(String vehicleId) {
        List<Trip> result = new ArrayList<>();
        for (Map.Entry<String, String> e : assignments.entrySet()) {
            Trip t = trips.get(e.getKey());
            if (e.getValue().equals(vehicleId) && t != null) result.add(t);
        }
        result.sort(Comparator.comparingInt(Trip::depart).thenComparing(Trip::id));
        return result;
    }

    /** @return trips with no vehicle, ordered by departure then id */
    public List<Trip> unassignedTrips() {
        List<Trip> result = new ArrayList<>();
        for (Trip t : trips.values()) if (!assignments.containsKey(t.id())) result.add(t);
        result.sort(Comparator.comparingInt(Trip::depart).thenComparing(Trip::id));
        return result;
    }

    /** Wear after today's assigned trips are driven. */
    public Usage projectedUsage(Vehicle vehicle) {
        Usage u = vehicle.usage();
        for (Trip t : tripsOf(vehicle.id())) u = u.plusTrip(t.duration());
        return u;
    }

    /** Where the vehicle will be after its last assigned trip. */
    public String projectedLocation(Vehicle vehicle) {
        List<Trip> mine = tripsOf(vehicle.id());
        return mine.isEmpty() ? vehicle.location() : mine.get(mine.size() - 1).to();
    }

    @Override public boolean equals(Object o) {
        return o instanceof DispatchState s && vehicles.equals(s.vehicles)
                && trips.equals(s.trips) && assignments.equals(s.assignments);
    }
    @Override public int hashCode() { return Objects.hash(vehicles, trips, assignments); }
    @Override public String toString() {
        return vehicles.size() + " vehicles, " + trips.size() + " trips, " + assignments.size() + " assigned";
    }
}
