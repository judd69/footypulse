package footypulse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/** CLI tests, fully offline against examples/ snapshots. */
class CliTest {

    record Result(int code, String out, String err) {
    }

    static Result run(String... args) {
        ByteArrayOutputStream outBuf = new ByteArrayOutputStream();
        ByteArrayOutputStream errBuf = new ByteArrayOutputStream();
        int code = Main.run(args,
                new PrintStream(outBuf, true, StandardCharsets.UTF_8),
                new PrintStream(errBuf, true, StandardCharsets.UTF_8),
                TestUtil.NOW);
        return new Result(code,
                outBuf.toString(StandardCharsets.UTF_8),
                errBuf.toString(StandardCharsets.UTF_8));
    }

    @Test
    void nextEplFromSnapshots() {
        Result r = run("--from-file", "examples", "next", "--league", "EPL");
        assertEquals(0, r.code(), r.err());
        assertTrue(r.out().contains("Manchester United vs Sunderland"));
        assertTrue(r.out().contains("Thu 31 Dec 2026, 01:00 IST (19:30 UTC)"));
        assertTrue(r.out().contains("in 17h 08m"));
        assertTrue(r.out().contains("Old Trafford"));
    }

    @Test
    void globalFlagsWorkAfterSubcommand() {
        // The argparse bug class: --from-file/--json after the subcommand
        // must not be silently dropped (which would hit the live API).
        Result r = run("next", "--league", "ISL", "--from-file", "examples");
        assertEquals(0, r.code(), r.err());
        assertTrue(r.out().contains("East Bengal vs Odisha"));
        assertTrue(r.out().contains("17:00 IST"));
    }

    @Test
    void globalFlagsWorkBeforeSubcommand() {
        Result r = run("--json", "--from-file", "examples", "next", "--league=EPL");
        assertEquals(0, r.code(), r.err());
        assertTrue(r.out().startsWith("{\"kind\":\"next\""));
        assertTrue(r.out().contains("\"home\":\"Manchester United\""));
    }

    @Test
    void jsonFlagAfterSubcommand() {
        Result r = run("--from-file", "examples", "results", "--league", "ISL", "--json");
        assertEquals(0, r.code(), r.err());
        assertTrue(r.out().contains("\"kind\":\"results\""));
        assertTrue(r.out().contains("\"homeScore\":2"));
    }

    @Test
    void defaultCommandIsNextAcrossAllLeagues() {
        Result r = run("--from-file", "examples");
        assertEquals(0, r.code(), r.err());
        assertTrue(r.out().contains("Manchester United vs Sunderland"));
        assertTrue(r.out().contains("East Bengal vs Odisha"));
        assertTrue(r.out().contains("Chanmari vs Real Kashmir"));
    }

    @Test
    void resultsAllLeagues() {
        Result r = run("--from-file", "examples", "results");
        assertEquals(0, r.code(), r.err());
        assertTrue(r.out().contains("Everton 0-0 Manchester City"));
        assertTrue(r.out().contains("Goa 2-1 Mohun Bagan Super Giant"));
    }

    @Test
    void liveReportsNoSoccerHonestly() {
        Result r = run("--from-file", "examples", "live");
        assertEquals(0, r.code(), r.err());
        assertTrue(r.out().contains("No live soccer in the feed right now"));
        assertTrue(r.out().contains("filters to soccer"));
    }

    @Test
    void liveJsonCountsFeed() {
        Result r = run("--from-file", "examples", "live", "--json");
        assertEquals(0, r.code(), r.err());
        assertTrue(r.out().contains("\"soccerEvents\":0"));
        assertTrue(r.out().contains("\"feedEvents\":"));
    }

    @Test
    void leaguesListsAllNine() {
        Result r = run("leagues");
        assertEquals(0, r.code(), r.err());
        for (League l : League.ALL) {
            assertTrue(r.out().contains(l.code()), l.code());
            assertTrue(r.out().contains(l.apiName()), l.apiName());
        }
    }

    @Test
    void teamEastBengal() {
        Result r = run("--from-file", "examples", "team", "East", "Bengal");
        assertEquals(0, r.code(), r.err());
        assertTrue(r.out().contains("East Bengal — Indian Super League"));
        assertTrue(r.out().contains("East Bengal vs Odisha"));
        assertTrue(r.out().contains("Salt Lake Stadium"));
    }

    @Test
    void teamManchesterUnitedJson() {
        Result r = run("--from-file", "examples", "team", "Manchester United", "--json");
        assertEquals(0, r.code(), r.err());
        assertTrue(r.out().contains("\"kind\":\"team\""));
        assertTrue(r.out().contains("\"name\":\"Manchester United\""));
        assertTrue(r.out().contains("Nottingham Forest"));
    }

    @Test
    void unknownLeagueExitsNonZeroListingValid() {
        Result r = run("--from-file", "examples", "next", "--league", "XYZ");
        assertEquals(2, r.code());
        assertTrue(r.err().contains("unknown league 'XYZ'"));
        assertTrue(r.err().contains("EPL"));
        assertTrue(r.err().contains("ISL"));
        assertTrue(r.err().contains("CHAMPIONSHIP"));
    }

    @Test
    void unknownCommandIsUsageError() {
        Result r = run("standings");
        assertEquals(2, r.code());
        assertTrue(r.err().contains("unknown command 'standings'"));
    }

    @Test
    void unknownOptionIsUsageError() {
        Result r = run("--bogus", "next");
        assertEquals(2, r.code());
        assertTrue(r.err().contains("unknown option '--bogus'"));
    }

    @Test
    void missingSnapshotIsClearErrorExit1() {
        Result r = run("--from-file", "examples-does-not-exist", "next", "--league", "EPL");
        assertEquals(1, r.code());
        assertTrue(r.err().contains("will not invent scores"));
    }

    @Test
    void teamWithoutNameIsUsageError() {
        Result r = run("--from-file", "examples", "team");
        assertEquals(2, r.code());
        assertTrue(r.err().contains("team needs a name"));
    }

    @Test
    void helpAndVersion() {
        assertEquals(0, run("--help").code());
        assertTrue(run("--help").out().contains("FootyPulse"));
        assertTrue(run("--version").out().contains("footypulse " + Main.VERSION));
    }

    @Test
    void leagueFlagMissingValueIsUsageError() {
        Result r = run("next", "--league");
        assertEquals(2, r.code());
        assertTrue(r.err().contains("valid:"));
    }

    @Test
    void fromFileEqualsFormWorks() {
        Result r = run("next", "--league", "EPL", "--from-file=examples");
        assertEquals(0, r.code(), r.err());
        assertTrue(r.out().contains("Sunderland"));
    }

    @Test
    void honestNoteInTextAndJson() {
        assertTrue(run("--from-file", "examples", "next").out()
                .contains("one next + one past event per league"));
        assertTrue(run("--from-file", "examples", "next", "--json").out()
                .contains("No standings"));
    }
}
