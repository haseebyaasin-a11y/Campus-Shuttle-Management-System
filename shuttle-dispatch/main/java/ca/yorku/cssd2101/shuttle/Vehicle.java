package ca.yorku.cssd2101.shuttle;

import ca.yorku.cssd2101.shuttle.Trip.Ids;

import java.util.Objects;

/**
 * A shuttle bus
 *
 * @param location where the bus is at the start of the day
 * @param usage    wear since its last service, before today's trips
 * @param rule     when it must be serviced
 */
public record Vehicle(String id, int seats, String location, Usage usage,
                      MaintenanceRule rule, VehicleStatus status) {
    public Vehicle {
        id = Ids.require(id, "vehicle id");
        if (seats <= 0) throw new IllegalArgumentException("seats must be positive");
        location = Ids.require(location, "location");
        Objects.requireNonNull(usage, "usage");
        Objects.requireNonNull(rule, "rule");
        Objects.requireNonNull(status, "status");
    }

    public Vehicle withStatus(VehicleStatus s) {
        return new Vehicle(id, seats, location, usage, rule, s);
    }
    public Vehicle withUsage(Usage u) {
        return new Vehicle(id, seats, location, u, rule, status);
    }
    public Vehicle withLocation(String l) {
        return new Vehicle(id, seats, l, usage, rule, status);
    }

    /** Wear since the last service: minutes driven and trips completed. Immutable. */
    public record Usage(int minutes, int trips) {
        public static final Usage ZERO = new Usage(0, 0);

        public Usage {
            if (minutes < 0 || trips < 0) throw new IllegalArgumentException("usage must not be negative");
        }

        /** @return usage after one more trip of the given length (overflow throws ArithmeticException) */
        public Usage plusTrip(int tripMinutes) {
            return new Usage(Math.addExact(minutes, tripMinutes), Math.addExact(trips, 1));
        }
    }

    /** Whether a vehicle may be given trips. */
    public enum VehicleStatus { IN_SERVICE, GROUNDED }
}
