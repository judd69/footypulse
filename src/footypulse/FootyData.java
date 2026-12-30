package footypulse;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Parsing + time maths for TheSportsDB responses.
 *
 * <p>Honest-data rules baked in here: the public test key returns ONE
 * next and ONE past event per league (verified 2026-12-30), so parsers
 * return exactly what the feed sent — never a padded fixture list. The
 * livescore feed ignores league parameters and returns every sport, so
 * {@link #soccerOnly} filters client-side and callers report how many
 * non-soccer events were dropped.
 *
 * <p>Kickoff timestamps from the API ({@code strTimestamp}) are UTC with
 * no offset suffix; FootyPulse treats them as UTC and always shows IST
 * (Asia/Kolkata) first, UTC second.
 */
public final class FootyData {

    public static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    private static final DateTimeFormatter IST_FMT =
            DateTimeFormatter.ofPattern("EEE d MMM yyyy, HH:mm", Locale.ENGLISH);
    private static final DateTimeFormatter UTC_FMT =
            DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH);
    private static final DateTimeFormatter DAY_FMT =
            DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.ENGLISH);

    private FootyData() {
    }

    /** One match (fixture, result, or live game) as the feed describes it. */
    public record Match(
            String id,
            String leagueId,
            String league,
            String sport,
            String home,
            String away,
            String homeBadge,
            String awayBadge,
            String venue,
            String round,
            Instant kickoffUtc,
            Integer homeScore,
            Integer awayScore,
            String status,
            String progress) {

        public boolean hasScore() {
            return homeScore != null && awayScore != null;
        }

        public String scoreLine() {
            return hasScore() ? homeScore + "-" + awayScore : "vs";
        }

        public boolean isSoccer() {
            return "Soccer".equalsIgnoreCase(sport);
        }
    }

    /** A team found by searchteams.php. */
    public record Team(String id, String name, String league, String sport,
                       String country, String stadium, String badge) {
    }

    // ------------------------------------------------------------- parsing

    /** Parses {"events":[...]} / {"results":[...]} / {"livescore":[...]} / null lists. */
    public static List<Match> parseMatches(String json) {
        Map<String, Object> root = Json.obj(Json.parse(json));
        Object list = firstPresent(root, "events", "results", "livescore");
        List<Match> out = new ArrayList<>();
        if (list == null) {
            return out;
        }
        for (Object item : Json.arr(list)) {
            out.add(toMatch(Json.obj(item)));
        }
        return out;
    }

    public static List<Team> parseTeams(String json) {
        Map<String, Object> root = Json.obj(Json.parse(json));
        Object list = root.get("teams");
        List<Team> out = new ArrayList<>();
        if (list == null) {
            return out;
        }
        for (Object item : Json.arr(list)) {
            Map<String, Object> t = Json.obj(item);
            out.add(new Team(
                    str(t, "idTeam"), str(t, "strTeam"), str(t, "strLeague"),
                    str(t, "strSport"), str(t, "strCountry"), str(t, "strStadium"),
                    str(t, "strBadge")));
        }
        return out;
    }

    private static Match toMatch(Map<String, Object> e) {
        return new Match(
                str(e, "idEvent"),
                str(e, "idLeague"),
                str(e, "strLeague"),
                str(e, "strSport"),
                str(e, "strHomeTeam"),
                str(e, "strAwayTeam"),
                str(e, "strHomeTeamBadge"),
                str(e, "strAwayTeamBadge"),
                str(e, "strVenue"),
                str(e, "intRound"),
                parseKickoff(e),
                integer(e, "intHomeScore"),
                integer(e, "intAwayScore"),
                str(e, "strStatus"),
                str(e, "strProgress"));
    }

    /**
     * strTimestamp ("2027-01-03T11:30:00", UTC, no offset) wins; falls
     * back to dateEvent + strTime. Returns null when neither is usable —
     * callers must say "kickoff time not in feed", not guess.
     */
    static Instant parseKickoff(Map<String, Object> e) {
        String ts = str(e, "strTimestamp");
        if (ts != null && !ts.isBlank()) {
            try {
                return LocalDateTime.parse(ts.trim()).toInstant(ZoneOffset.UTC);
            } catch (RuntimeException ignored) {
                // fall through to date+time
            }
        }
        String date = str(e, "dateEvent");
        String time = str(e, "strTime");
        if (date != null && !date.isBlank()) {
            String t = (time == null || time.isBlank()) ? "00:00:00" : time.trim();
            if (t.length() == 5) {
                t = t + ":00";
            }
            try {
                return LocalDateTime.parse(date.trim() + "T" + t).toInstant(ZoneOffset.UTC);
            } catch (RuntimeException ignored) {
                return null;
            }
        }
        return null;
    }

    /** Soccer only, from a mixed-sport livescore feed. */
    public static List<Match> soccerOnly(List<Match> matches) {
        return matches.stream().filter(Match::isSoccer).toList();
    }

    // ---------------------------------------------------------------- time

    /** "Sun 3 Jan 2027, 17:00 IST (11:30 UTC)" — IST first, always. */
    public static String kickoffLabel(Instant kickoffUtc) {
        if (kickoffUtc == null) {
            return "kickoff time not in feed";
        }
        return IST_FMT.format(kickoffUtc.atZone(IST)) + " IST ("
                + UTC_FMT.format(kickoffUtc.atZone(ZoneOffset.UTC)) + " UTC)";
    }

    /** Day label in IST, e.g. "Thu 31 Dec 2026" for a 19:30 UTC kickoff. */
    public static String istDay(Instant kickoffUtc) {
        return kickoffUtc == null ? "" : DAY_FMT.format(kickoffUtc.atZone(IST));
    }

    /**
     * Human countdown from {@code now} to kickoff: "in 3d 4h 12m",
     * "in 5h 03m", "in 42m", "in under a minute", "kicked off 2h 05m ago".
     */
    public static String countdown(Instant kickoffUtc, Instant now) {
        if (kickoffUtc == null) {
            return "";
        }
        Duration d = Duration.between(now, kickoffUtc);
        if (d.isNegative()) {
            return "kicked off " + span(d.negated()) + " ago";
        }
        if (d.toSeconds() < 60) {
            return "kicks off in under a minute";
        }
        return "in " + span(d);
    }

    private static String span(Duration d) {
        long days = d.toDays();
        long hours = d.toHoursPart();
        long mins = d.toMinutesPart();
        if (days > 0) {
            return days + "d " + hours + "h " + String.format(Locale.ROOT, "%02dm", mins);
        }
        if (d.toHours() > 0) {
            return d.toHours() + "h " + String.format(Locale.ROOT, "%02dm", mins);
        }
        return Math.max(1, d.toMinutes()) + "m";
    }

    // -------------------------------------------------------------- helpers

    private static Object firstPresent(Map<String, Object> root, String... keys) {
        for (String k : keys) {
            if (root.containsKey(k)) {
                return root.get(k);
            }
        }
        return null;
    }

    static String str(Map<String, Object> map, String key) {
        Object v = map.get(key);
        if (v == null) {
            return null;
        }
        String s = Json.strOrNum(v).trim();
        return s.isEmpty() || s.equalsIgnoreCase("null") ? null : s;
    }

    static Integer integer(Map<String, Object> map, String key) {
        String s = str(map, key);
        if (s == null) {
            return null;
        }
        try {
            return Integer.valueOf(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
