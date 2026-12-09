package ca.yorku.cssd2101.shuttle;

import ca.yorku.cssd2101.shuttle.Vehicle.Usage;
import ca.yorku.cssd2101.shuttle.Vehicle.VehicleStatus;
import ca.yorku.cssd2101.shuttle.MaintenanceRule.RuleFormatter;
import ca.yorku.cssd2101.shuttle.MaintenanceRule.RuleParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

/** Storage port: the service depends on this interface, never on files directly. */
public interface DispatchRepository {
    /**
     * Reads the stored state.
     *
     * @return the stored state; a missing store means a new empty state
     * @throws IOException if the store exists but cannot be read or is malformed
     *                     (a damaged store is never treated as empty)
     */
    DispatchState load() throws IOException;

    /**
     * Replaces the stored state completely or not at all.
     *
     * @param state the state to store
     * @throws IOException if saving failed; the previous stored state must be intact
     */
    void save(DispatchState state) throws IOException;

    /** Keeps the state in memory. Useful for tests and demos. */
    public static final class InMemoryRepository implements DispatchRepository {
        private DispatchState stored = DispatchState.empty();

        @Override public DispatchState load() { return stored; }
        @Override public void save(DispatchState state) { stored = state; }
    }

    /**
     * Stores the state in one text file, one record per line:
     * <pre>
     * SHUTTLE 1
     * V|id|seats|location|usedMinutes|usedTrips|status|rule
     * T|id|from|to|depart|arrive|passengers
     * A|tripId|vehicleId
     * </pre>
     *
     * <p>Save: write a temp file beside the target, then atomically move it over the target. If any
     * step fails the old file is untouched and the temp file is removed. There is no non-atomic
     * fallback. Load: strict; any bad line fails the whole load (never "empty on error").
     *
     * <p>Limits: atomic replacement only; no power-loss durability, no cross-process locking.
     */
    public static final class FileRepository implements DispatchRepository {
        private static final long MAX_BYTES = 1_000_000;

        /** The atomic move step, injectable so tests can make it fail. */
        @FunctionalInterface
        public interface Mover {
            /**
             * Moves a file onto the target, replacing it.
             *
             * @param from the file to move
             * @param to   the target
             * @throws IOException if the move fails
             */
            void move(Path from, Path to) throws IOException;
        }

        private final Path file;
        private final Mover mover;

        /**
         * Stores the state in the given file, replacing it with an atomic move.
         *
         * @param file the data file; it need not exist yet
         */
        public FileRepository(Path file) {
            this(file, (from, to) -> Files.move(from, to, StandardCopyOption.ATOMIC_MOVE));
        }

        /**
         * Same as the one-argument constructor, but with a custom move step so tests can make it fail.
         *
         * @param file  the data file
         * @param mover the step that moves the finished temp file onto the data file
         */
        public FileRepository(Path file, Mover mover) {
            this.file = file;
            this.mover = mover;
        }

        @Override public void save(DispatchState state) throws IOException {
            String text = encode(state);
            Path dir = file.toAbsolutePath().getParent();
            Path temp = Files.createTempFile(dir, "dispatch", ".tmp");
            try {
                Files.writeString(temp, text, StandardCharsets.UTF_8);
                mover.move(temp, file);
            } catch (IOException | RuntimeException e) {
                Files.deleteIfExists(temp);
                throw e;
            }
        }

        @Override public DispatchState load() throws IOException {
            if (!Files.exists(file)) return DispatchState.empty();
            if (Files.size(file) > MAX_BYTES) throw new IOException("file too large");
            List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
            if (lines.isEmpty() || !lines.get(0).equals("SHUTTLE 1")) {
                throw new IOException("missing or unsupported header");
            }
            DispatchState state = DispatchState.empty();
            for (int i = 1; i < lines.size(); i++) {
                try {
                    state = apply(state, lines.get(i).split("\\|", -1));
                } catch (RuntimeException e) {
                    throw new IOException("line " + (i + 1) + ": " + e.getMessage(), e);
                }
            }
            return state;
        }

        private static DispatchState apply(DispatchState s, String[] f) {
            switch (f[0]) {
                case "V" -> {
                    expect(f, 8);
                    Vehicle v = new Vehicle(f[1], Integer.parseInt(f[2]), f[3],
                            new Usage(Integer.parseInt(f[4]), Integer.parseInt(f[5])),
                            RuleParser.parse(f[7]), VehicleStatus.valueOf(f[6]));
                    if (s.vehicle(v.id()).isPresent()) throw new IllegalArgumentException("duplicate vehicle " + v.id());
                    return s.withVehicle(v);
                }
                case "T" -> {
                    expect(f, 7);
                    Trip t = new Trip(f[1], f[2], f[3], Integer.parseInt(f[4]),
                            Integer.parseInt(f[5]), Integer.parseInt(f[6]));
                    if (s.trip(t.id()).isPresent()) throw new IllegalArgumentException("duplicate trip " + t.id());
                    return s.withTrip(t);
                }
                case "A" -> {
                    expect(f, 3);
                    if (s.assignments().containsKey(f[1])) throw new IllegalArgumentException("duplicate assignment " + f[1]);
                    return s.withAssignment(f[1], f[2]);
                }
                default -> throw new IllegalArgumentException("unknown record type '" + f[0] + "'");
            }
        }

        private static void expect(String[] f, int n) {
            if (f.length != n) throw new IllegalArgumentException("expected " + n + " fields, got " + f.length);
        }

        private static String encode(DispatchState s) {
            StringBuilder sb = new StringBuilder("SHUTTLE 1\n");
            for (Vehicle v : s.vehicles().values()) {
                sb.append("V|").append(v.id()).append('|').append(v.seats()).append('|').append(v.location())
                  .append('|').append(v.usage().minutes()).append('|').append(v.usage().trips())
                  .append('|').append(v.status()).append('|').append(RuleFormatter.format(v.rule())).append('\n');
            }
            for (Trip t : s.trips().values()) {
                sb.append("T|").append(t.id()).append('|').append(t.from()).append('|').append(t.to())
                  .append('|').append(t.depart()).append('|').append(t.arrive()).append('|')
                  .append(t.passengers()).append('\n');
            }
            s.assignments().forEach((trip, vehicle) -> sb.append("A|").append(trip).append('|').append(vehicle).append('\n'));
            return sb.toString();
        }
    }
}
