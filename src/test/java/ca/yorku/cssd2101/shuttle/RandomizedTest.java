package ca.yorku.cssd2101.shuttle;

import static ca.yorku.cssd2101.shuttle.Fixtures.bus;
import static ca.yorku.cssd2101.shuttle.Fixtures.trip;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ca.yorku.cssd2101.shuttle.AssignmentPolicy.LeastUsed;
import ca.yorku.cssd2101.shuttle.AssignmentPolicy.SmallestSufficient;
import ca.yorku.cssd2101.shuttle.DispatchService.EditResult;
import ca.yorku.cssd2101.shuttle.DispatchRepository.InMemoryRepository;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * Seeded random actions. After EVERY action, three things are checked:
 * (1) the current state passes the validator, (2) a rejected or failed action left the state equal,
 * (3) an independent, simpler oracle agrees that no vehicle has overlapping trips or a location jump.
 * A fixed seed makes any failure reproducible; it does not prove every sequence is safe.
 */
class RandomizedTest {
    static final String[] STOPS = {"A", "B", "C"};

    @Test
    void invariantsHoldAfterEveryRandomAction() {
        Random rnd = new Random(210107);
        var validator = new DispatchValidator(10);
        var service = new DispatchService(new InMemoryRepository(), validator);
        String[] limits = {"M120", "M300", "T3", "any(M200,T4)"};
        for (int i = 1; i <= 4; i++) {
            service.addVehicle(bus("V" + i, 10 + rnd.nextInt(40), STOPS[rnd.nextInt(3)], limits[rnd.nextInt(4)]));
        }
        int tripCount = 0;
        int accepted = 0;
        int rejected = 0;
        for (int step = 0; step < 3000; step++) {
            DispatchState before = service.state();
            EditResult result;
            switch (rnd.nextInt(8)) {
                case 0, 1 -> {
                    String from = STOPS[rnd.nextInt(3)];
                    String to = STOPS[(java.util.Arrays.asList(STOPS).indexOf(from) + 1 + rnd.nextInt(2)) % 3];
                    int depart = rnd.nextInt(1200);
                    result = service.addTrip(trip("T" + (++tripCount), from, to, depart,
                            depart + 20 + rnd.nextInt(120), rnd.nextInt(50)));
                }
                case 2, 3, 4 -> result = service.assign("T" + (1 + rnd.nextInt(Math.max(1, tripCount))),
                        "V" + (1 + rnd.nextInt(4)));
                case 5 -> result = service.unassign("T" + (1 + rnd.nextInt(Math.max(1, tripCount))));
                case 6 -> result = service.autoAssign(rnd.nextBoolean() ? new SmallestSufficient() : new LeastUsed());
                default -> {
                    int pick = rnd.nextInt(4);
                    result = pick == 0 ? service.ground("V" + (1 + rnd.nextInt(4)))
                           : pick == 1 ? service.restore("V" + (1 + rnd.nextInt(4)))
                           : pick == 2 ? service.performMaintenance("V" + (1 + rnd.nextInt(4)))
                           : service.closeDay();
                    if (pick == 3) tripCount = 0;
                }
            }
            if (result instanceof EditResult.Accepted) accepted++;
            else {
                rejected++;
                assertEquals(before, service.state(), "rejected action changed state at step " + step);
            }
            assertTrue(validator.validate(service.state()).isEmpty(), "invalid state at step " + step);
            oracle(service.state());
        }
        assertTrue(accepted > 100 && rejected > 100, "test should exercise both outcomes");
    }

    /** Independent check written without the validator: simple nested loops. */
    static void oracle(DispatchState s) {
        for (String vid : s.vehicles().keySet()) {
            List<Trip> mine = s.tripsOf(vid);
            String where = s.vehicles().get(vid).location();
            for (int i = 0; i < mine.size(); i++) {
                assertEquals(where, mine.get(i).from(), "location jump for " + vid);
                where = mine.get(i).to();
                if (i > 0) assertTrue(mine.get(i).depart() >= mine.get(i - 1).arrive() + 10, "gap for " + vid);
                assertTrue(mine.get(i).passengers() <= s.vehicles().get(vid).seats(), "seats for " + vid);
            }
        }
    }
}
