package footypulse;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;

/** Reads the saved TheSportsDB snapshots in examples/ for the test suite. */
final class TestUtil {

    /** Fixed "now" for deterministic countdowns: 2026-12-30 07:52 IST = 02:22 UTC. */
    static final Instant NOW = Instant.parse("2026-12-30T02:22:00Z");

    private TestUtil() {
    }

    static String snapshot(String name) {
        try {
            return Files.readString(Path.of("examples", name));
        } catch (IOException e) {
            throw new AssertionError("missing test snapshot examples/" + name, e);
        }
    }
}
