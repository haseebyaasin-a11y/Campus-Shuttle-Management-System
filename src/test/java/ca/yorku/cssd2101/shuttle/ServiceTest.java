package ca.yorku.cssd2101.shuttle;

import static ca.yorku.cssd2101.shuttle.Fixtures.bus;
import static ca.yorku.cssd2101.shuttle.Fixtures.trip;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ca.yorku.cssd2101.shuttle.AssignmentPolicy.LeastUsed;
import ca.yorku.cssd2101.shuttle.AssignmentPolicy.SmallestSufficient;
import ca.yorku.cssd2101.shuttle.DispatchService.EditResult;
import ca.yorku.cssd2101.shuttle.Vehicle.Usage;
import ca.yorku.cssd2101.shuttle.DispatchRepository.InMemoryRepository;

import java.io.IOException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ServiceTest {
    DispatchService service;
    InMemoryRepository repo;

    @BeforeEach
    void setUp() {
        repo = new InMemoryRepository();
        service = new DispatchService(repo, new DispatchValidator(10));
        service.addVehicle(bus("V1", 20, "A", "M600"));
        service.addVehicle(bus("V2", 40, "A", "M600"));
        service.addTrip(trip("T1", "A", "B", 60, 120, 15));
    }

    // R14: the headline promise: a rejected change leaves state equal, memory and store
    @Test
    void rejectedAssignLeavesStateUnchanged() {
        service.addTrip(trip("T2", "A", "B", 60, 120, 35));
        DispatchState before = service.state();
        EditResult r = service.assign("T2", "V1");          // 35 pax, V1 has 20 seats
        assertTrue(r instanceof EditResult.Rejected);
        assertEquals(before, service.state());
        assertEquals(before, repo.load());
    }

    @Test
    void acceptedAssignIsPublishedAndStored() {
        assertTrue(service.assign("T1", "V1") instanceof EditResult.Accepted);
        assertEquals("V1", service.state().vehicleOf("T1").orElseThrow());
        assertEquals(service.state(), repo.load());
    }

    @Test
    void unknownIdsAreRejectedTogether() {
        var r = (EditResult.Rejected) service.assign("NOPE", "GHOST");
        assertEquals(2, r.violations().size());
    }

    @Test
    void doubleAssignmentIsRejected() {
        service.assign("T1", "V1");
        var r = (EditResult.Rejected) service.assign("T1", "V2");
        assertEquals(new Violation.AlreadyAssigned("T1", "V1"), r.violations().get(0));
    }

    @Test
    void duplicateIdsAreRejected() {
        assertTrue(service.addVehicle(bus("V1", 5, "A", "M60")) instanceof EditResult.Rejected);
        assertTrue(service.addTrip(trip("T1", "A", "B", 1, 2, 1)) instanceof EditResult.Rejected);
    }

    @Test
    void unassignFreesTheTrip() {
        service.assign("T1", "V1");
        service.unassign("T1");
        assertEquals(1, service.state().unassignedTrips().size());
        assertTrue(service.unassign("T1") instanceof EditResult.Rejected);
    }

    // R15: failed save keeps the old state
    @Test
    void failedSaveKeepsMemoryUnchanged() {
        DispatchRepository failing = new DispatchRepository() {
            public DispatchState load() { return DispatchState.empty(); }
            public void save(DispatchState s) throws IOException { throw new IOException("disk full"); }
        };
        var svc = new DispatchService(failing, new DispatchValidator(10));
        var result = svc.addVehicle(bus("V1", 20, "A", "M600"));
        assertEquals(new EditResult.StorageFailed("disk full"), result);
        assertEquals(DispatchState.empty(), svc.state());
    }

    // R16: grounding releases trips
    @Test
    void groundingReleasesTripsAsUncovered() {
        service.assign("T1", "V1");
        service.ground("V1");
        assertEquals(1, service.state().unassignedTrips().size());
        assertTrue(service.assign("T1", "V1") instanceof EditResult.Rejected);   // grounded
        service.restore("V1");
        assertTrue(service.assign("T1", "V1") instanceof EditResult.Accepted);
    }

    // R17: auto assignment respects every rule; two policies, same validator
    @Test
    void smallestSufficientPicksSmallestBusThatFits() {
        service.autoAssign(new SmallestSufficient());
        assertEquals("V1", service.state().vehicleOf("T1").orElseThrow());
    }

    @Test
    void leastUsedPicksTheFresherBus() {
        service.performMaintenance("V1");
        service.addVehicle(bus("V3", 20, "A", "M600").withUsage(new Usage(300, 5)));
        service.autoAssign(new LeastUsed());
        assertEquals("V1", service.state().vehicleOf("T1").orElseThrow());
    }

    @Test
    void bothPoliciesProduceStatesThatPassTheValidator() {
        var validator = new DispatchValidator(10);
        for (AssignmentPolicy p : new AssignmentPolicy[] {new SmallestSufficient(), new LeastUsed()}) {
            var repo2 = new InMemoryRepository();
            var s = new DispatchService(repo2, validator);
            s.addVehicle(bus("V1", 20, "A", "M600"));
            s.addVehicle(bus("V2", 40, "A", "M600"));
            s.addTrip(trip("T1", "A", "B", 60, 120, 15));
            s.addTrip(trip("T2", "B", "A", 130, 190, 30));
            s.autoAssign(p);
            assertTrue(validator.validate(s.state()).isEmpty());
        }
    }

    @Test
    void autoAssignLeavesImpossibleTripsUncovered() {
        service.addTrip(trip("T9", "A", "B", 60, 120, 500));    // no bus is big enough
        service.autoAssign(new SmallestSufficient());
        assertEquals(1, service.state().unassignedTrips().size());
        assertEquals("T9", service.state().unassignedTrips().get(0).id());
    }

    // R18: wear accumulates across days and the vehicle moves
    @Test
    void closeDayAddsWearMovesVehicleAndClearsTrips() {
        service.assign("T1", "V1");
        service.closeDay();
        var v1 = service.state().vehicle("V1").orElseThrow();
        assertEquals(new Usage(60, 1), v1.usage());
        assertEquals("B", v1.location());
        assertTrue(service.state().trips().isEmpty());
    }

    @Test
    void wearFromEarlierDaysCountsTowardTheLimit() {
        service.addVehicle(bus("V9", 20, "A", "M100").withUsage(new Usage(50, 0)));
        service.addTrip(trip("T5", "A", "B", 200, 260, 1));      // 60 min: 50 + 60 = 110 > 100
        var r = (EditResult.Rejected) service.assign("T5", "V9");
        assertTrue(r.violations().get(0) instanceof Violation.MaintenanceDue);
        service.performMaintenance("V9");
        assertTrue(service.assign("T5", "V9") instanceof EditResult.Accepted);
    }

    // R19: stored data that breaks rules is refused at startup
    @Test
    void startupRejectsStoredStateThatBreaksRules() {
        var bad = DispatchState.empty().withAssignment("T1", "V1");
        var repo2 = new InMemoryRepository();
        repo2.save(bad);
        assertThrows(IllegalStateException.class, () -> new DispatchService(repo2, new DispatchValidator(10)));
    }
}
