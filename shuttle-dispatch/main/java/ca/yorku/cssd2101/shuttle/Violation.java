package ca.yorku.cssd2101.shuttle;

/** One specific reason a change is refused. A rejection carries every reason found, not just the first. */
public sealed interface Violation {
    /** @return a plain-language sentence naming the vehicle/trip involved */
    String describe();

    record Duplicate(String kind, String id) implements Violation {
        public String describe() {
            return kind + " " + id + " already exists";
        }
    }
    record UnknownTrip(String id) implements Violation {
        public String describe() {
            return "no trip " + id;
        }
    }
    record UnknownVehicle(String id) implements Violation {
        public String describe() {
            return "no vehicle " + id;
        }
    }
    record AlreadyAssigned(String tripId, String vehicleId) implements Violation {
        public String describe() {
            return "trip " + tripId + " is already covered by " + vehicleId;
        }
    }
    record NotAssigned(String tripId) implements Violation {
        public String describe() {
            return "trip " + tripId + " has no vehicle";
        }
    }
    record VehicleGrounded(String vehicleId, String tripId) implements Violation {
        public String describe() {
            return vehicleId + " is grounded and cannot cover " + tripId;
        }
    }
    record TooSmall(String vehicleId, String tripId, int seats, int passengers) implements Violation {
        public String describe() {
            return vehicleId + " has " + seats + " seats but " + tripId + " expects " + passengers + " passengers";
        }
    }
    record WrongLocation(String vehicleId, String tripId, String vehicleAt, String tripFrom) implements Violation {
        public String describe() {
            return vehicleId + " would be at " + vehicleAt + " but " + tripId + " leaves from " + tripFrom;
        }
    }
    record Overlap(String vehicleId, String firstTrip, String secondTrip) implements Violation {
        public String describe() {
            return vehicleId + " cannot cover " + firstTrip + " and " + secondTrip + ": they overlap";
        }
    }
    record TurnaroundTooShort(String vehicleId, String firstTrip, String secondTrip, int gap, int required)
            implements Violation {
        public String describe() {
            return vehicleId + " has only " + gap + " min between " + firstTrip + " and " + secondTrip
                    + " (needs " + required + ")";
        }
    }
    record MaintenanceDue(String vehicleId, String tripId, String detail) implements Violation {
        public String describe() {
            return vehicleId + " cannot finish " + tripId + " without service: " + detail;
        }
    }
}
