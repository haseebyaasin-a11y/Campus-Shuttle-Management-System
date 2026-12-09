package ca.yorku.cssd2101.shuttle;

import ca.yorku.cssd2101.shuttle.Vehicle.Usage;
import ca.yorku.cssd2101.shuttle.Vehicle.VehicleStatus;
import ca.yorku.cssd2101.shuttle.MaintenanceRule.LimitCheck;
import ca.yorku.cssd2101.shuttle.MaintenanceRule.MarginExplainer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Checks a whole {@link DispatchState} against every dispatch rule and returns ALL violations.
 * Never changes anything. Rules, per vehicle, walking its trips in departure order:
 * <ol>
 *   <li>vehicle exists, trip exists, vehicle is IN_SERVICE</li>
 *   <li>seats >= passengers</li>
 *   <li>location continuity: a trip leaves from where the vehicle is</li>
 *   <li>no overlap, and at least {@code turnaround} minutes between trips</li>
 *   <li>maintenance: usage after each trip stays within the rule (exactly at the limit passes)</li>
 * </ol>
 * Cost: O(T log T) per call (T = assigned trips), since trips are sorted per vehicle.
 */
public final class DispatchValidator {
    private final int turnaround;

    /**
     * Creates a validator.
     *
     * @param turnaroundMinutes minimum minutes between consecutive trips of one vehicle
     * @throws IllegalArgumentException if negative
     */
    public DispatchValidator(int turnaroundMinutes) {
        if (turnaroundMinutes < 0) throw new IllegalArgumentException("turnaround must not be negative");
        this.turnaround = turnaroundMinutes;
    }

    /**
     * Gives the required gap between trips.
     *
     * @return the minimum minutes between consecutive trips of one vehicle
     */
    public int turnaround() { return turnaround; }

    /**
     * Checks the whole state against every dispatch rule. Never changes anything.
     *
     * @param state the state to check
     * @return every violation found; empty if the state is valid
     */
    public List<Violation> validate(DispatchState state) {
        List<Violation> out = new ArrayList<>();
        for (Map.Entry<String, String> e : state.assignments().entrySet()) {
            if (state.trip(e.getKey()).isEmpty()) out.add(new Violation.UnknownTrip(e.getKey()));
            if (state.vehicle(e.getValue()).isEmpty()) out.add(new Violation.UnknownVehicle(e.getValue()));
        }
        for (Vehicle v : state.vehicles().values()) checkVehicle(state, v, out);
        return out;
    }

    private void checkVehicle(DispatchState state, Vehicle v, List<Violation> out) {
        List<Trip> trips = state.tripsOf(v.id());
        String location = v.location();
        Usage usage = v.usage();
        Trip previous = null;
        boolean maintenanceReported = false;

        for (Trip t : trips) {
            if (v.status() == VehicleStatus.GROUNDED) out.add(new Violation.VehicleGrounded(v.id(), t.id()));
            if (v.seats() < t.passengers()) {
                out.add(new Violation.TooSmall(v.id(), t.id(), v.seats(), t.passengers()));
            }
            if (previous != null) {
                if (t.depart() < previous.arrive()) {
                    out.add(new Violation.Overlap(v.id(), previous.id(), t.id()));
                } else if (t.depart() - previous.arrive() < turnaround) {
                    out.add(new Violation.TurnaroundTooShort(
                            v.id(), previous.id(), t.id(), t.depart() - previous.arrive(), turnaround));
                }
            }
            if (!t.from().equals(location)) {
                out.add(new Violation.WrongLocation(v.id(), t.id(), location, t.from()));
            }
            usage = usage.plusTrip(t.duration());
            if (!maintenanceReported && !LimitCheck.within(v.rule(), usage)) {
                out.add(new Violation.MaintenanceDue(v.id(), t.id(), MarginExplainer.explain(v.rule(), usage)));
                maintenanceReported = true;     // every later trip would also fail; report once
            }
            location = t.to();
            previous = t;
        }
    }
}
