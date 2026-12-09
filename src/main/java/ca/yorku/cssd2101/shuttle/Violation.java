package ca.yorku.cssd2101.shuttle;

/** One specific reason a change is refused. A rejection carries every reason found, not just the first. */
public sealed interface Violation {
    /**
     * Explains the refusal in plain language.
     *
     * @return a sentence naming the vehicle or trip involved
     */
    String describe();

    /**
     * An item with this id already exists.
     *
     * @param kind what was being added, "vehicle" or "trip"
     * @param id   the id that is already taken
     */
    record Duplicate(String kind, String id) implements Violation {
        public String describe() {
            return kind + " " + id + " already exists";
        }
    }
    /**
     * A referenced trip does not exist.
     *
     * @param id the missing trip id
     */
    record UnknownTrip(String id) implements Violation {
        public String describe() {
            return "no trip " + id;
        }
    }
    /**
     * A referenced vehicle does not exist.
     *
     * @param id the missing vehicle id
     */
    record UnknownVehicle(String id) implements Violation {
        public String describe() {
            return "no vehicle " + id;
        }
    }
    /**
     * The trip already has a vehicle.
     *
     * @param tripId    the trip
     * @param vehicleId the vehicle that already covers it
     */
    record AlreadyAssigned(String tripId, String vehicleId) implements Violation {
        public String describe() {
            return "trip " + tripId + " is already covered by " + vehicleId;
        }
    }
    /**
     * The trip has no vehicle to take it from.
     *
     * @param tripId the trip
     */
    record NotAssigned(String tripId) implements Violation {
        public String describe() {
            return "trip " + tripId + " has no vehicle";
        }
    }
    /**
     * The vehicle is grounded and cannot cover trips.
     *
     * @param vehicleId the grounded vehicle
     * @param tripId    the trip it was given
     */
    record VehicleGrounded(String vehicleId, String tripId) implements Violation {
        public String describe() {
            return vehicleId + " is grounded and cannot cover " + tripId;
        }
    }
    /**
     * The vehicle has fewer seats than the trip expects passengers.
     *
     * @param vehicleId  the vehicle
     * @param tripId     the trip
     * @param seats      seats on the vehicle
     * @param passengers passengers the trip expects
     */
    record TooSmall(String vehicleId, String tripId, int seats, int passengers) implements Violation {
        public String describe() {
            return vehicleId + " has " + seats + " seats but " + tripId + " expects " + passengers + " passengers";
        }
    }
    /**
     * The vehicle would not be where the trip starts.
     *
     * @param vehicleId the vehicle
     * @param tripId    the trip
     * @param vehicleAt where the vehicle would be after its earlier trips
     * @param tripFrom  the stop the trip leaves from
     */
    record WrongLocation(String vehicleId, String tripId, String vehicleAt, String tripFrom) implements Violation {
        public String describe() {
            return vehicleId + " would be at " + vehicleAt + " but " + tripId + " leaves from " + tripFrom;
        }
    }
    /**
     * Two trips of one vehicle overlap in time.
     *
     * @param vehicleId  the vehicle
     * @param firstTrip  the earlier trip
     * @param secondTrip the later trip
     */
    record Overlap(String vehicleId, String firstTrip, String secondTrip) implements Violation {
        public String describe() {
            return vehicleId + " cannot cover " + firstTrip + " and " + secondTrip + ": they overlap";
        }
    }
    /**
     * Two consecutive trips of one vehicle are closer together than the required turnaround.
     *
     * @param vehicleId  the vehicle
     * @param firstTrip  the earlier trip
     * @param secondTrip the later trip
     * @param gap         minutes actually between them
     * @param required    minutes required
     */
    record TurnaroundTooShort(String vehicleId, String firstTrip, String secondTrip, int gap, int required)
            implements Violation {
        public String describe() {
            return vehicleId + " has only " + gap + " min between " + firstTrip + " and " + secondTrip
                    + " (needs " + required + ")";
        }
    }
    /**
     * The vehicle would pass its maintenance limit during the trip.
     *
     * @param vehicleId the vehicle
     * @param tripId    the trip it cannot finish without service
     * @param detail    how far over the limit it would be
     */
    record MaintenanceDue(String vehicleId, String tripId, String detail) implements Violation {
        public String describe() {
            return vehicleId + " cannot finish " + tripId + " without service: " + detail;
        }
    }
}
