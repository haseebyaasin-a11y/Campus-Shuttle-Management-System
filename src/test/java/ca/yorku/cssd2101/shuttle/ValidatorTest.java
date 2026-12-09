package ca.yorku.cssd2101.shuttle;

import static ca.yorku.cssd2101.shuttle.Fixtures.bus;
import static ca.yorku.cssd2101.shuttle.Fixtures.trip;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ca.yorku.cssd2101.shuttle.Vehicle.VehicleStatus;

import java.util.List;
import org.junit.jupiter.api.Test;

class ValidatorTest {
    final DispatchValidator validator = new DispatchValidator(10);

    DispatchState world(String rule) {
        return DispatchState.empty().withVehicle(bus("V1", 20, "A", rule));
    }

    List<Violation> check(DispatchState s) { return validator.validate(s); }

    // R7: location continuity
    @Test
    void firstTripMustLeaveFromVehicleLocation() {
        var s = world("M600").withTrip(trip("T1", "B", "C", 60, 120, 5)).withAssignment("T1", "V1");
        assertEquals(List.of(new Violation.WrongLocation("V1", "T1", "A", "B")), check(s));
    }

    @Test
    void secondTripMustLeaveWhereFirstEnded() {
        var s = world("M600")
                .withTrip(trip("T1", "A", "B", 60, 120, 5)).withTrip(trip("T2", "C", "A", 150, 200, 5))
                .withAssignment("T1", "V1").withAssignment("T2", "V1");
        assertEquals(List.of(new Violation.WrongLocation("V1", "T2", "B", "C")), check(s));
    }

    @Test
    void roundTripIsValid() {
        var s = world("M600")
                .withTrip(trip("T1", "A", "B", 60, 120, 5)).withTrip(trip("T2", "B", "A", 130, 190, 5))
                .withAssignment("T1", "V1").withAssignment("T2", "V1");
        assertTrue(check(s).isEmpty());
    }

    // R8: turnaround boundary (10 min): exactly 10 passes, 9 fails
    @Test
    void turnaroundExactlyAtMinimumPasses() {
        var s = world("M600")
                .withTrip(trip("T1", "A", "B", 60, 120, 5)).withTrip(trip("T2", "B", "A", 130, 190, 5))
                .withAssignment("T1", "V1").withAssignment("T2", "V1");
        assertTrue(check(s).isEmpty());
    }

    @Test
    void turnaroundOneMinuteShortFails() {
        var s = world("M600")
                .withTrip(trip("T1", "A", "B", 60, 120, 5)).withTrip(trip("T2", "B", "A", 129, 190, 5))
                .withAssignment("T1", "V1").withAssignment("T2", "V1");
        assertEquals(List.of(new Violation.TurnaroundTooShort("V1", "T1", "T2", 9, 10)), check(s));
    }

    @Test
    void overlapIsReportedAsOverlap() {
        var s = world("M600")
                .withTrip(trip("T1", "A", "B", 60, 120, 5)).withTrip(trip("T2", "B", "A", 100, 190, 5))
                .withAssignment("T1", "V1").withAssignment("T2", "V1");
        assertEquals(List.of(new Violation.Overlap("V1", "T1", "T2")), check(s));
    }

    // R9: capacity boundary
    @Test
    void seatsExactlyEnoughPassesOneShortFails() {
        var ok = world("M600").withTrip(trip("T1", "A", "B", 60, 120, 20)).withAssignment("T1", "V1");
        assertTrue(check(ok).isEmpty());
        var bad = world("M600").withTrip(trip("T1", "A", "B", 60, 120, 21)).withAssignment("T1", "V1");
        assertEquals(List.of(new Violation.TooSmall("V1", "T1", 20, 21)), check(bad));
    }

    // R10: maintenance boundary: 60-min limit, 60-min trip passes, 61 fails
    @Test
    void maintenanceExactlyAtLimitPasses() {
        var s = world("M60").withTrip(trip("T1", "A", "B", 60, 120, 5)).withAssignment("T1", "V1");
        assertTrue(check(s).isEmpty());
    }

    @Test
    void maintenanceOneMinuteOverFailsWithExplanation() {
        var s = world("M60").withTrip(trip("T1", "A", "B", 60, 121, 5)).withAssignment("T1", "V1");
        var v = check(s);
        assertEquals(1, v.size());
        assertEquals(new Violation.MaintenanceDue("V1", "T1", "minutes exceeded by 1 (limit 60)"), v.get(0));
    }

    @Test
    void maintenanceAccumulatesAcrossTrips() {
        var s = world("T2")
                .withTrip(trip("T1", "A", "B", 60, 70, 1)).withTrip(trip("T2", "B", "A", 80, 90, 1))
                .withTrip(trip("T3", "A", "B", 100, 110, 1))
                .withAssignment("T1", "V1").withAssignment("T2", "V1").withAssignment("T3", "V1");
        var v = check(s);
        assertEquals(1, v.size());
        assertEquals("T3", ((Violation.MaintenanceDue) v.get(0)).tripId());
    }

    // R11: all violations reported together, not just the first
    @Test
    void severalViolationsAreAllReported() {
        var s = world("M10").withTrip(trip("T1", "B", "C", 60, 120, 99)).withAssignment("T1", "V1");
        var v = check(s);
        assertEquals(3, v.size());
        assertTrue(v.stream().anyMatch(x -> x instanceof Violation.TooSmall));
        assertTrue(v.stream().anyMatch(x -> x instanceof Violation.WrongLocation));
        assertTrue(v.stream().anyMatch(x -> x instanceof Violation.MaintenanceDue));
    }

    // R12: grounded vehicles and dangling references
    @Test
    void groundedVehicleCannotCoverTrips() {
        var s = DispatchState.empty()
                .withVehicle(bus("V1", 20, "A", "M600").withStatus(VehicleStatus.GROUNDED))
                .withTrip(trip("T1", "A", "B", 60, 120, 5)).withAssignment("T1", "V1");
        assertEquals(List.of(new Violation.VehicleGrounded("V1", "T1")), check(s));
    }

    @Test
    void unknownReferencesAreReported() {
        var s = DispatchState.empty().withAssignment("T9", "V9");
        assertEquals(2, check(s).size());
    }

    // R13: domain objects validate themselves
    @Test
    void tripRejectsBadTimesAndSameStops() {
        assertThrows(IllegalArgumentException.class, () -> new Trip("T", "A", "A", 60, 120, 1));
        assertThrows(IllegalArgumentException.class, () -> new Trip("T", "A", "B", 120, 120, 1));
        assertThrows(IllegalArgumentException.class, () -> new Trip("T", "A", "B", 60, 1441, 1));
        assertThrows(IllegalArgumentException.class, () -> new Trip("bad id", "A", "B", 60, 120, 1));
    }
}
