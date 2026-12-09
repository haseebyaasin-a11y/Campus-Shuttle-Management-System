package ca.yorku.cssd2101.shuttle;

import static ca.yorku.cssd2101.shuttle.Fixtures.bus;
import static ca.yorku.cssd2101.shuttle.Fixtures.trip;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ca.yorku.cssd2101.shuttle.DispatchService.EditResult;
import ca.yorku.cssd2101.shuttle.DispatchRepository.FileRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class FileRepositoryTest {
    static Path tempDir() throws IOException { return Files.createTempDirectory("shuttle-test"); }

    static DispatchState sample() {
        return DispatchState.empty()
                .withVehicle(bus("V1", 20, "A", "any(M240,T6)"))
                .withTrip(trip("T1", "A", "B", 60, 120, 5))
                .withAssignment("T1", "V1");
    }

    // R20: round trip
    @Test
    void saveThenLoadGivesEqualState() throws IOException {
        Path file = tempDir().resolve("d.txt");
        var repo = new FileRepository(file);
        repo.save(sample());
        assertEquals(sample(), new FileRepository(file).load());
    }

    @Test
    void missingFileMeansEmptyState() throws IOException {
        assertEquals(DispatchState.empty(), new FileRepository(tempDir().resolve("none.txt")).load());
    }

    // R21: a damaged file is an error, never "empty"
    @Test
    void corruptFilesAreRejected() throws IOException {
        String[] bad = {
            "",                                         // empty file
            "WRONG 1\n",                                // bad header
            "SHUTTLE 1\nX|1\n",                         // unknown record
            "SHUTTLE 1\nV|V1|abc|A|0|0|IN_SERVICE|M60\n",   // bad number
            "SHUTTLE 1\nV|V1|20|A|0|0|IN_SERVICE|M60\nV|V1|20|A|0|0|IN_SERVICE|M60\n",  // duplicate id
            "SHUTTLE 1\nT|T1|A|A|60|120|5\n",           // trip to same stop
            "SHUTTLE 1\nV|V1|20|A|0|0|IN_SERVICE|bogus\n",  // bad rule
        };
        for (String content : bad) {
            Path file = tempDir().resolve("d.txt");
            Files.writeString(file, content);
            assertThrows(IOException.class, () -> new FileRepository(file).load());
        }
    }

    @Test
    void startupWithCorruptFileFailsAndLeavesFileUntouched() throws IOException {
        Path file = tempDir().resolve("d.txt");
        Files.writeString(file, "garbage");
        byte[] before = Files.readAllBytes(file);
        assertThrows(IllegalStateException.class,
                () -> new DispatchService(new FileRepository(file), new DispatchValidator(10)));
        assertArrayEquals(before, Files.readAllBytes(file));
    }

    // R22: failed atomic move: old bytes intact, no temp file left, service keeps old state
    @Test
    void failedMoveKeepsOldFileAndLeavesNoTempFile() throws IOException {
        Path dir = tempDir();
        Path file = dir.resolve("d.txt");
        new FileRepository(file).save(sample());
        byte[] before = Files.readAllBytes(file);

        var failing = new FileRepository(file, (from, to) -> { throw new IOException("move refused"); });
        var service = new DispatchService(failing, new DispatchValidator(10));
        DispatchState stateBefore = service.state();

        var result = service.addVehicle(bus("V2", 10, "A", "M60"));
        assertTrue(result instanceof EditResult.StorageFailed);
        assertEquals(stateBefore, service.state());
        assertArrayEquals(before, Files.readAllBytes(file));
        try (var files = Files.list(dir)) {
            assertEquals(1, files.count());          // only d.txt, the temp file was cleaned up
        }
    }

    @Test
    void stateSurvivesRestart() throws IOException {
        Path file = tempDir().resolve("d.txt");
        var first = new DispatchService(new FileRepository(file), new DispatchValidator(10));
        first.addVehicle(bus("V1", 20, "A", "M600"));
        first.addTrip(trip("T1", "A", "B", 60, 120, 5));
        first.assign("T1", "V1");
        var second = new DispatchService(new FileRepository(file), new DispatchValidator(10));
        assertEquals(first.state(), second.state());
    }
}
