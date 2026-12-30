package footypulse;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/**
 * Replays saved TheSportsDB snapshots from a directory, so the CLI and
 * the tests can run fully offline. Snapshot files are verbatim API
 * responses captured 2026-12-30, named after the endpoint they came
 * from, e.g.:
 *
 * <ul>
 *   <li>{@code next-epl.json} / {@code past-epl.json} — per-league next/past
 *   <li>{@code livescore.json} — the full mixed-sport livescore feed
 *   <li>{@code team-search-manchester-united.json} — searchteams result
 *   <li>{@code team-next-133612.json} / {@code team-last-133612.json}
 * </ul>
 */
public final class SnapshotStore implements DataSource {

    private final Path dir;

    public SnapshotStore(Path dir) {
        this.dir = dir;
    }

    private String read(String name) throws SportsDbClient.FootyException {
        Path path = dir.resolve(name);
        try {
            return Files.readString(path);
        } catch (IOException e) {
            throw new SportsDbClient.FootyException(0,
                    "Cannot read snapshot file " + path + ": " + e.getMessage()
                            + " — FootyPulse will not invent scores to fill the gap.");
        }
    }

    /** "Manchester United" -> "manchester-united" (snapshot filename stem). */
    static String slugify(String name) {
        return name.trim().toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
    }

    @Override
    public List<FootyData.Match> next(League league) throws SportsDbClient.FootyException {
        return FootyData.parseMatches(read("next-" + league.slug() + ".json"));
    }

    @Override
    public List<FootyData.Match> past(League league) throws SportsDbClient.FootyException {
        return FootyData.parseMatches(read("past-" + league.slug() + ".json"));
    }

    @Override
    public List<FootyData.Match> livescore() throws SportsDbClient.FootyException {
        return FootyData.parseMatches(read("livescore.json"));
    }

    @Override
    public List<FootyData.Team> searchTeams(String name) throws SportsDbClient.FootyException {
        return FootyData.parseTeams(read("team-search-" + slugify(name) + ".json"));
    }

    @Override
    public List<FootyData.Match> teamNext(String teamId) throws SportsDbClient.FootyException {
        return FootyData.parseMatches(read("team-next-" + teamId + ".json"));
    }

    @Override
    public List<FootyData.Match> teamLast(String teamId) throws SportsDbClient.FootyException {
        return FootyData.parseMatches(read("team-last-" + teamId + ".json"));
    }
}
