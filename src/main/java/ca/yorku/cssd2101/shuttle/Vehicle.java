package ca.yorku.cssd2101.shuttle;

import ca.yorku.cssd2101.shuttle.Trip.Ids;

import java.util.Objects;

/**
 * A shuttle bus.
 *
 * @param id       vehicle identifier, normalized
 * @param seats    number of seats; positive
 * @param location where the bus is at the start of the day
 * @param usage    wear since its last service, before today's trips
 * @param rule     when it must be serviced
 * @param status   whether it may be given trips
 */
public record Vehicle(String id, int seats, String location, Usage usage,
                      MaintenanceRule rule, VehicleStatus status) {
    /**
     * Validates and normalizes the components.
     *
     * @throws NullPointerException     if a component is null
     * @throws IllegalArgumentException if the id or location is badly formed or seats is not positive
     */
    public Vehicle {
        id = Ids.require(id, "vehicle id");
        if (seats <= 0) throw new IllegalArgumentException("seats must be positive");
        location = Ids.require(location, "location");
        Objects.requireNonNull(usage, "usage");
        Objects.requireNonNull(rule, "rule");
        Objects.requireNonNull(status, "status");
    }

    /**
     * Copy with a different status.
     *
     * @param s the new status
     * @return a new vehicle; this one is unchanged
     */
    public Vehicle withStatus(VehicleStatus s) {
        return new Vehicle(id, seats, location, usage, rule, s);
    }
    /**
     * Copy with different wear.
     *
     * @param u the new usage
     * @return a new vehicle; this one is unchanged
     */
    public Vehicle withUsage(Usage u) {
        return new Vehicle(id, seats, location, u, rule, status);
    }
    /**
     * Copy at a different location.
     *
     * @param l the new location
     * @return a new vehicle; this one is unchanged
     */
    public Vehicle withLocation(String l) {
        return new Vehicle(id, seats, l, usage, rule, status);
    }

    /**
     * Wear since the last service: minutes driven and trips completed. Immutable.
     *
     * @param minutes minutes driven; not negative
     * @param trips   trips completed; not negative
     */
    public record Usage(int minutes, int trips) {
        /**
         * No wear: a freshly serviced vehicle.
         */
        public static final Usage ZERO = new Usage(0, 0);

        /**
         * Checks that neither count is negative.
         *
         * @throws IllegalArgumentException if minutes or trips is negative
         */
        public Usage {
            if (minutes < 0 || trips < 0) throw new IllegalArgumentException("usage must not be negative");
        }

        /**
         * Adds one trip to the wear.
         *
         * @param tripMinutes length of the trip in minutes
         * @return usage after one more trip of the given length
         * @throws ArithmeticException if a count would overflow
         */
        public Usage plusTrip(int tripMinutes) {
            return new Usage(Math.addExact(minutes, tripMinutes), Math.addExact(trips, 1));
        }
    }

    /** Whether a vehicle may be given trips. */
    public enum VehicleStatus {
        /** Available to cover trips. */
        IN_SERVICE,
        /** Broken down; cannot cover trips until restored. */
        GROUNDED
    }
}
