package ca.yorku.cssd2101.shuttle;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

/** Reads commands and prints results in plain language. Contains no dispatch rules. */
public final class Cli {
    private final DispatchService service;
    private final Scanner in;
    private final PrintStream out;

    /**
     * Creates a command line over a service.
     *
     * @param service the service that holds the state and enforces the rules
     * @param in      where commands are read from
     * @param out     where results are printed
     */
    public Cli(DispatchService service, Scanner in, PrintStream out) {
        this.service = service;
        this.in = in;
        this.out = out;
    }

    /**
     * Reads and runs commands until the input ends or the user types {@code quit}.
     * Blank lines and lines starting with {@code #} are skipped.
     */
    public void run() {
        out.println("Campus shuttle dispatch. Type 'help' to see what you can do.");
        while (in.hasNextLine()) {
            String line = in.nextLine().strip();
            if (line.isEmpty() || line.startsWith("#")) continue;
            out.println("> " + line);
            if (line.equalsIgnoreCase("quit")) break;
            try {
                out.println(handle(line.split("\\s+")));
            } catch (IllegalArgumentException | ArrayIndexOutOfBoundsException | ArithmeticException e) {
                out.println("That didn't work: " + friendly(e) + "\nType 'help' to see the right format.");
            }
        }
    }

    /**
     * Runs one command.
     *
     * @param a the command split on whitespace; {@code a[0]} is the verb
     * @return the text to show the user
     * @throws IllegalArgumentException        if a value is invalid
     * @throws ArrayIndexOutOfBoundsException  if the command is missing arguments
     * @throws ArithmeticException             if a number overflows
     */
    String handle(String[] a) {
        return switch (a[0].toLowerCase()) {
            case "help" -> HELP;
            case "vehicle" -> {
                Vehicle v = new Vehicle(a[1], Integer.parseInt(a[2]), a[3], Vehicle.Usage.ZERO,
                        MaintenanceRule.RuleParser.parse(a[4]), Vehicle.VehicleStatus.IN_SERVICE);
                yield show(service.addVehicle(v), "Added bus " + v.id() + ": " + v.seats()
                        + " seats, starts the day at " + v.location() + ", needs service after "
                        + MaintenanceRule.RuleDescriber.describe(v.rule()) + ".");
            }
            case "trip" -> {
                Trip t = new Trip(a[1], a[2], a[3], Trip.TimeOfDay.parse(a[4]), Trip.TimeOfDay.parse(a[5]),
                        Integer.parseInt(a[6]));
                yield show(service.addTrip(t), "Added trip " + t.id() + ": " + t.from() + " to " + t.to()
                        + ", leaves " + Trip.TimeOfDay.format(t.depart()) + ", arrives "
                        + Trip.TimeOfDay.format(t.arrive()) + " (" + t.duration() + " min), "
                        + t.passengers() + " passengers.");
            }
            case "assign" -> {
                String trip = Trip.Ids.require(a[1], "trip"), bus = Trip.Ids.require(a[2], "bus");
                yield show(service.assign(trip, bus), "Done: bus " + bus + " will drive trip " + trip + ".");
            }
            case "unassign" -> {
                String trip = Trip.Ids.require(a[1], "trip");
                yield show(service.unassign(trip), "Done: trip " + trip + " has no bus now.");
            }
            case "auto" -> {
                AssignmentPolicy p = policy(a[1]);
                yield show(service.autoAssign(p), "Auto-assigned using the '" + p.name()
                        + "' policy. Type 'status' to see the result.");
            }
            case "ground" -> {
                String bus = Trip.Ids.require(a[1], "bus");
                yield show(service.ground(bus), "Bus " + bus + " is grounded (broken down). Its trips now have no bus.");
            }
            case "restore" -> {
                String bus = Trip.Ids.require(a[1], "bus");
                yield show(service.restore(bus), "Bus " + bus + " is back in service.");
            }
            case "service" -> {
                String bus = Trip.Ids.require(a[1], "bus");
                yield show(service.performMaintenance(bus), "Bus " + bus + " was serviced: its wear is reset to 0.");
            }
            case "endday" -> show(service.closeDay(),
                    "Day closed. Today's driving was added to each bus's wear, each bus moved to where "
                            + "its last trip ended, and today's trips were cleared.");
            case "vehicles", "buses" -> vehicles();
            case "trips" -> trips();
            case "status" -> status();
            case "explain" -> explain(Trip.Ids.require(a[1], "bus"));
            default -> "I don't know '" + a[0] + "'. Type 'help' to see the commands.";
        };
    }

    private static AssignmentPolicy policy(String name) {
        return switch (name.toLowerCase()) {
            case "smallest" -> new AssignmentPolicy.SmallestSufficient();
            case "least" -> new AssignmentPolicy.LeastUsed();
            default -> throw new IllegalArgumentException("choose 'smallest' (smallest bus that fits) "
                    + "or 'least' (bus that has driven the least)");
        };
    }

    private static String show(DispatchService.EditResult result, String success) {
        return switch (result) {
            case DispatchService.EditResult.Accepted ok -> success;
            case DispatchService.EditResult.Rejected r -> {
                List<String> lines = new ArrayList<>();
                lines.add("Not allowed. Nothing was changed, because:");
                for (Violation v : r.violations()) lines.add("  - " + v.describe());
                yield String.join("\n", lines);
            }
            case DispatchService.EditResult.StorageFailed f ->
                    "Could not save, so nothing was changed. Reason: " + f.reason();
        };
    }

    private String vehicles() {
        DispatchState s = service.state();
        if (s.vehicles().isEmpty()) return "No buses yet. Add one with: vehicle V1 20 MARKHAM M240";
        List<String> lines = new ArrayList<>();
        for (Vehicle v : s.vehicles().values()) {
            Vehicle.Usage today = s.projectedUsage(v);
            lines.add("Bus " + v.id() + " - " + v.seats() + " seats - starts the day at " + v.location() + " - "
                    + (v.status() == Vehicle.VehicleStatus.IN_SERVICE ? "in service" : "GROUNDED (cannot take trips)"));
            lines.add("    wear since last service: " + v.usage().minutes() + " min driven, "
                    + v.usage().trips() + " trips");
            if (!today.equals(v.usage())) {
                lines.add("    with today's trips it would be: " + today.minutes() + " min driven, "
                        + today.trips() + " trips");
            }
            lines.add("    needs service after: " + MaintenanceRule.RuleDescriber.describe(v.rule()));
        }
        return String.join("\n", lines);
    }

    private String trips() {
        DispatchState s = service.state();
        if (s.trips().isEmpty()) return "No trips yet. Add one with: trip T1 MARKHAM KEELE 08:00 09:00 15";
        List<String> lines = new ArrayList<>();
        for (Trip t : s.trips().values()) {
            lines.add("Trip " + t.id() + ": " + t.from() + " to " + t.to() + ", "
                    + Trip.TimeOfDay.format(t.depart()) + "-" + Trip.TimeOfDay.format(t.arrive())
                    + " (" + t.duration() + " min), " + t.passengers() + " passengers - "
                    + s.vehicleOf(t.id()).map(b -> "driven by bus " + b).orElse("NO BUS YET"));
        }
        return String.join("\n", lines);
    }

    private String status() {
        DispatchState s = service.state();
        List<String> lines = new ArrayList<>();
        for (Vehicle v : s.vehicles().values()) {
            List<Trip> mine = s.tripsOf(v.id());
            if (mine.isEmpty()) {
                lines.add("Bus " + v.id() + ": no trips today (stays at " + v.location() + ")");
                continue;
            }
            List<String> parts = new ArrayList<>();
            for (Trip t : mine) {
                parts.add(t.id() + " (" + Trip.TimeOfDay.format(t.depart()) + ", " + t.from() + " to " + t.to() + ")");
            }
            lines.add("Bus " + v.id() + " starts at " + v.location() + " and drives: " + String.join(", ", parts));
        }
        List<Trip> uncovered = s.unassignedTrips();
        lines.add(uncovered.isEmpty() ? "Every trip has a bus."
                : "Trips with no bus yet: " + uncovered.stream().map(Trip::id).toList());
        return String.join("\n", lines);
    }

    private String explain(String busId) {
        DispatchState s = service.state();
        Vehicle v = s.vehicle(busId).orElseThrow(() -> new IllegalArgumentException("there is no bus " + busId));
        return "Bus " + v.id() + " needs service after " + MaintenanceRule.RuleDescriber.describe(v.rule()) + ".\n"
                + "After today's trips: " + MaintenanceRule.MarginExplainer.explain(v.rule(), s.projectedUsage(v)) + ".";
    }

    private static String friendly(Exception e) {
        if (e instanceof ArrayIndexOutOfBoundsException) return "that command is missing some information";
        if (e instanceof NumberFormatException) return "expected a number but got something else";
        return e.getMessage();
    }

    private static final String HELP = """
            SETUP
              vehicle <id> <seats> <startStop> <serviceRule>
                  adds a bus.   e.g.  vehicle V1 20 MARKHAM M240
                  = bus V1, 20 seats, starts at MARKHAM, needs service after 240 minutes of driving
                  serviceRule:  M240 = 240 minutes of driving   T6 = 6 trips
                                any(M240,T6) = whichever limit comes first
              trip <id> <from> <to> <leaves> <arrives> <passengers>
                  adds a trip.  e.g.  trip T1 MARKHAM KEELE 08:00 09:00 15
                  = trip T1 from MARKHAM to KEELE, 08:00 to 09:00, 15 passengers
            DISPATCHING
              assign <trip> <bus>       give a trip to a bus (checks every rule first)
              unassign <trip>           take a trip off its bus
              auto smallest | least     assign every trip it can:
                                          smallest = smallest bus that fits
                                          least    = bus that has driven the least
            BUS EVENTS
              ground <bus>              bus broke down; its trips lose their bus
              restore <bus>             bus is fixed
              service <bus>             bus was serviced; its wear goes back to 0
              endday                    day over: add wear, move buses, clear trips
            LOOKING
              vehicles | trips | status | explain <bus>
            quit                        leave the program""";
}
