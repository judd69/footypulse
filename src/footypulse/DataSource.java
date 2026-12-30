package footypulse;

import java.util.List;

/**
 * Where FootyPulse gets its data: the live TheSportsDB API
 * ({@link SportsDbClient}) or saved snapshots replayed offline
 * ({@link SnapshotStore}). Both return exactly what the feed sent.
 */
public interface DataSource {

    /** Next fixture(s) the feed returns for a league (one on the test key). */
    List<FootyData.Match> next(League league) throws SportsDbClient.FootyException;

    /** Last result(s) the feed returns for a league (one on the test key). */
    List<FootyData.Match> past(League league) throws SportsDbClient.FootyException;

    /** Raw livescore feed — ALL sports; callers filter to soccer. */
    List<FootyData.Match> livescore() throws SportsDbClient.FootyException;

    /** Team search by name (searchteams.php). */
    List<FootyData.Team> searchTeams(String name) throws SportsDbClient.FootyException;

    /** A team's next fixture(s) by team id (eventsnext.php). */
    List<FootyData.Match> teamNext(String teamId) throws SportsDbClient.FootyException;

    /** A team's last result(s) by team id (eventslast.php). */
    List<FootyData.Match> teamLast(String teamId) throws SportsDbClient.FootyException;
}
