package footypulse;

import com.sun.net.httpserver.HttpServer;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * FootyPulse CLI — EPL + ISL first, live football scores, next fixtures
 * and last results from TheSportsDB, kickoffs in IST.
 *
 * <pre>
 *   java -jar build/footypulse.jar                      next fixture per league
 *   java -jar build/footypulse.jar live                 live soccer now
 *   java -jar build/footypulse.jar next [--league EPL]  next fixture(s)
 *   java -jar build/footypulse.jar results [--league ISL]
 *   java -jar build/footypulse.jar leagues              tracked leagues
 *   java -jar build/footypulse.jar team East Bengal     a team's next + last
 *   java -jar build/footypulse.jar --json next          machine-readable
 *   java -jar build/footypulse.jar --from-file examples next   offline replay
 *   java -jar build/footypulse.jar --serve [port]       dashboard on localhost
 * </pre>
 *
 * Global flags (--json, --from-file, --league, --serve) work before OR
 * after the subcommand. Exit codes: 0 ok, 1 data/API error, 2 usage
 * error (including an unknown league, which lists the valid codes).
 * FootyPulse never invents scores: if the API cannot be reached and no
 * --from-file snapshot directory was given, it errors and exits 1.
 */
public final class Main {

    public static final String VERSION = "1.0.0";

    private static final String HELP = """
            FootyPulse — EPL + ISL first: live scores, next fixtures, last results (TheSportsDB).
            Usage: java -jar build/footypulse.jar [options] [command]
              (no command)              next fixture per league, kickoff in IST
              live                      live soccer right now (feed filtered to soccer)
              next [--league CODE]      next fixture(s) with IST countdown
              results [--league CODE]   last result(s)
              leagues                   tracked leagues and their codes
              team <name>               a team's next fixture + last result (e.g. team East Bengal)
              --league CODE             one league only (EPL, ISL, ILEAGUE, LALIGA, BUNDESLIGA,
                                        SERIEA, LIGUE1, UCL, CHAMPIONSHIP)
              --json                    machine-readable JSON output
              --from-file DIR           replay saved snapshots in DIR instead of the network
              --serve [port]            serve the dashboard on localhost (default 8080)
              --help                    this help
              --version                 print the version
            Data: TheSportsDB public test key — one next + one past event per league,
            no standings (empty on the test key). Exit codes: 0 ok, 1 data/API error,
            2 usage error.""";

    private Main() {
    }

    public static void main(String[] args) {
        System.setOut(new PrintStream(System.out, true, StandardCharsets.UTF_8));
        System.setErr(new PrintStream(System.err, true, StandardCharsets.UTF_8));
        System.exit(run(args, System.out, System.err, Instant.now()));
    }

    /** Parsed CLI options; global flags are collected wherever they appear. */
    record Options(boolean json, boolean serve, int servePort, Path fromFile,
                   String leagueCode, List<String> positional) {
    }

    static Options parse(String[] args, PrintStream err) {
        boolean json = false;
        boolean serve = false;
        int servePort = 8080;
        Path fromFile = null;
        String leagueCode = null;
        List<String> positional = new ArrayList<>();
        for (int i = 0; i < args.length; i++) {
            String a = args[i];
            switch (a) {
                case "--json" -> json = true;
                case "--serve" -> {
                    serve = true;
                    if (i + 1 < args.length && args[i + 1].matches("\\d+")) {
                        servePort = Integer.parseInt(args[++i]);
                    }
                }
                case "--from-file" -> {
                    if (i + 1 >= args.length) {
                        err.println("error: --from-file needs a directory path");
                        return null;
                    }
                    fromFile = Path.of(args[++i]);
                }
                case "--league" -> {
                    if (i + 1 >= args.length) {
                        err.println("error: --league needs a league code — valid: "
                                + League.validCodes());
                        return null;
                    }
                    leagueCode = args[++i];
                }
                default -> {
                    if (a.startsWith("--league=")) {
                        leagueCode = a.substring("--league=".length());
                    } else if (a.startsWith("--from-file=")) {
                        fromFile = Path.of(a.substring("--from-file=".length()));
                    } else if (a.startsWith("--")) {
                        err.println("error: unknown option '" + a + "' — see --help");
                        return null;
                    } else {
                        positional.add(a);
                    }
                }
            }
        }
        return new Options(json, serve, servePort, fromFile, leagueCode, positional);
    }

    /** Runs the CLI; returns the exit code (testable without System.exit). */
    public static int run(String[] args, PrintStream out, PrintStream err, Instant now) {
        for (String a : args) {
            if (a.equals("--help") || a.equals("-h")) {
                out.println(HELP);
                return 0;
            }
            if (a.equals("--version") || a.equals("-v")) {
                out.println("footypulse " + VERSION);
                return 0;
            }
        }
        Options o = parse(args, err);
        if (o == null) {
            return 2;
        }
        // Resolve the league filter up front so a typo fails before any fetch.
        List<League> leagues = League.ALL;
        if (o.leagueCode() != null) {
            Optional<League> found = League.byCode(o.leagueCode());
            if (found.isEmpty()) {
                err.println("error: unknown league '" + o.leagueCode()
                        + "' — valid leagues: " + League.validCodes());
                return 2;
            }
            leagues = List.of(found.get());
        }
        try {
            if (o.serve()) {
                return serve(o.servePort(), out, err);
            }
            DataSource source = o.fromFile() != null
                    ? new SnapshotStore(o.fromFile()) : new SportsDbClient();
            String command = o.positional().isEmpty() ? "next" : o.positional().get(0);
            switch (command) {
                case "next" -> {
                    List<List<FootyData.Match>> per = new ArrayList<>();
                    for (League l : leagues) {
                        per.add(source.next(l));
                    }
                    out.print(o.json() ? Report.matchesJson("next", leagues, per, now) + "\n"
                            : Report.nextReport(leagues, per, now));
                    return 0;
                }
                case "results", "past" -> {
                    List<List<FootyData.Match>> per = new ArrayList<>();
                    for (League l : leagues) {
                        per.add(source.past(l));
                    }
                    out.print(o.json() ? Report.matchesJson("results", leagues, per, now) + "\n"
                            : Report.resultsReport(leagues, per));
                    return 0;
                }
                case "live" -> {
                    List<FootyData.Match> feed = source.livescore();
                    out.print(o.json() ? Report.liveJson(feed, now) + "\n"
                            : Report.liveReport(feed, now));
                    return 0;
                }
                case "leagues" -> {
                    out.print(o.json() ? Report.leaguesJson() + "\n" : Report.leagues());
                    return 0;
                }
                case "team" -> {
                    return team(source, o, out, err, now);
                }
                default -> {
                    err.println("error: unknown command '" + command + "' — see --help");
                    return 2;
                }
            }
        } catch (SportsDbClient.FootyException e) {
            err.println("error: " + e.getMessage());
            return 1;
        }
    }

    private static int team(DataSource source, Options o, PrintStream out, PrintStream err,
                            Instant now) throws SportsDbClient.FootyException {
        if (o.positional().size() < 2) {
            err.println("error: team needs a name, e.g. team East Bengal");
            return 2;
        }
        String name = String.join(" ", o.positional().subList(1, o.positional().size()));
        List<FootyData.Team> teams = source.searchTeams(name).stream()
                .filter(t -> "Soccer".equalsIgnoreCase(t.sport()))
                .toList();
        if (teams.isEmpty()) {
            err.println("error: no soccer team found for '" + name
                    + "' in TheSportsDB — check the spelling, e.g. team East Bengal");
            return 1;
        }
        FootyData.Team team = teams.get(0);
        List<FootyData.Match> next = source.teamNext(team.id());
        List<FootyData.Match> last = source.teamLast(team.id());
        out.print(o.json() ? Report.teamJson(team, next, last, now) + "\n"
                : Report.teamReport(team, next, last, now));
        return 0;
    }

    private static int serve(int port, PrintStream out, PrintStream err) {
        try {
            HttpServer server = Serve.start(port);
            out.println("FootyPulse dashboard on http://127.0.0.1:" + port
                    + "/ — Ctrl-C to stop. The page fetches live data from TheSportsDB.");
            Object lock = new Object();
            synchronized (lock) {
                lock.wait();
            }
            server.stop(0);
            return 0;
        } catch (Exception e) {
            err.println("error: could not serve dashboard: " + e.getMessage());
            return 1;
        }
    }
}
