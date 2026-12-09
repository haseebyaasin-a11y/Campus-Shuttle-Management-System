package ca.yorku.cssd2101.shuttle;

import ca.yorku.cssd2101.shuttle.Vehicle.Usage;
import ca.yorku.cssd2101.shuttle.Vehicle.VehicleStatus;
import ca.yorku.cssd2101.shuttle.MaintenanceRule.RuleParser;

/** Small builders so tests read like requirements. Times are minutes since midnight. */
final class Fixtures {
    private Fixtures() { }

    static Vehicle bus(String id, int seats, String at, String rule) {
        return new Vehicle(id, seats, at, Usage.ZERO, RuleParser.parse(rule), VehicleStatus.IN_SERVICE);
    }

    static Vehicle bus(String id, int seats, String at, MaintenanceRule rule) {
        return new Vehicle(id, seats, at, Usage.ZERO, rule, VehicleStatus.IN_SERVICE);
    }

    static Trip trip(String id, String from, String to, int depart, int arrive, int pax) {
        return new Trip(id, from, to, depart, arrive, pax);
    }
}
