package ca.yorku.cssd2101.shuttle;

import ca.yorku.cssd2101.shuttle.DispatchRepository.FileRepository;
import ca.yorku.cssd2101.shuttle.DispatchRepository.InMemoryRepository;

import java.nio.file.Path;
import java.util.Scanner;

/**
 * Composition root: the only place that chooses concrete adapters.
 * Usage: {@code Main} (in-memory) or {@code Main data.txt} (saved to that file between runs).
 */
public final class Main {
    private static final int TURNAROUND_MINUTES = 10;

    private Main() { }

    /**
     * Starts the program.
     *
     * @param args optional: the path of a data file; without it the state lives in memory only
     */
    public static void main(String[] args) {
        DispatchRepository repo = args.length > 0 ? new FileRepository(Path.of(args[0])) : new InMemoryRepository();
        DispatchService service;
        try {
            service = new DispatchService(repo, new DispatchValidator(TURNAROUND_MINUTES));
        } catch (IllegalStateException e) {
            System.err.println("Cannot start: " + e.getMessage());
            System.exit(1);
            return;
        }
        new Cli(service, new Scanner(System.in), System.out).run();
    }
}
