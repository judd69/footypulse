package footypulse;

import java.time.Instant;
import java.util.List;

/**
 * Plain-text and JSON rendering. Every report carries the honest-data
 * note: the test key returns one next + one past event per league, so
 * what you see is the feed's next game, not a full fixture list.
 */
public final class Report {

    public static final String HONEST_NOTE =
            "Data: TheSportsDB public test key — one next + one past event per league, "
            + "so this is the feed's next game, not a full fixture list. "
            + "Scores are the provider feed, not official timing. No standings: "
            + "that endpoint is empty on the test key.";

    private Report() {
    }

    // ---------------------------------------------------------------- text

    public static String leagues() {
        StringBuilder sb = new StringBuilder("FootyPulse leagues (TheSportsDB ids verified 2026-12-30)\n");
        for (League l : League.ALL) {
            sb.append(String.format("  %-13s %-34s %s (id %d)%n",
                    l.code(), l.apiName(), l.country(), l.id()));
        }
        sb.append("\n").append(HONEST_NOTE).append("\n");
        return sb.toString();
    }

    /** One fixture line block: teams, kickoff IST+UTC, countdown, venue/round. */
    public static String fixture(FootyData.Match m, Instant now) {
        StringBuilder sb = new StringBuilder();
        sb.append("  ").append(m.home()).append(" vs ").append(m.away());
        if (m.hasScore()) {
            sb.append("  ").append(m.scoreLine());
        }
        sb.append("\n    ").append(FootyData.kickoffLabel(m.kickoffUtc()));
        String cd = FootyData.countdown(m.kickoffUtc(), now);
        if (!cd.isEmpty()) {
            sb.append("  ·  ").append(cd);
        }
        String meta = meta(m);
        if (!meta.isEmpty()) {
            sb.append("\n    ").append(meta);
        }
        return sb.toString();
    }

    /** One result line block: teams + score, date, venue/round. */
    public static String result(FootyData.Match m) {
        StringBuilder sb = new StringBuilder();
        sb.append("  ").append(m.home()).append(" ").append(m.scoreLine())
                .append(" ").append(m.away());
        if (m.status() != null) {
            sb.append("  (").append(m.status()).append(")");
        }
        sb.append("\n    ").append(FootyData.kickoffLabel(m.kickoffUtc()));
        String meta = meta(m);
        if (!meta.isEmpty()) {
            sb.append("\n    ").append(meta);
        }
        return sb.toString();
    }

    private static String meta(FootyData.Match m) {
        StringBuilder sb = new StringBuilder();
        if (m.venue() != null) {
            sb.append(m.venue());
        }
        if (m.round() != null) {
            if (sb.length() > 0) {
                sb.append("  ·  ");
            }
            sb.append("round ").append(m.round());
        }
        if (m.league() != null) {
            if (sb.length() > 0) {
                sb.append("  ·  ");
            }
            sb.append(m.league());
        }
        return sb.toString();
    }

    public static String nextReport(List<League> leagues,
                                    List<List<FootyData.Match>> perLeague, Instant now) {
        StringBuilder sb = new StringBuilder("Next fixture per league (kickoff in IST)\n");
        for (int i = 0; i < leagues.size(); i++) {
            sb.append("\n").append(leagues.get(i).code())
                    .append(" — ").append(leagues.get(i).apiName()).append("\n");
            List<FootyData.Match> ms = perLeague.get(i);
            if (ms.isEmpty()) {
                sb.append("  No next fixture in the feed right now.\n");
            }
            for (FootyData.Match m : ms) {
                sb.append(fixture(m, now)).append("\n");
            }
        }
        sb.append("\n").append(HONEST_NOTE).append("\n");
        return sb.toString();
    }

    public static String resultsReport(List<League> leagues,
                                       List<List<FootyData.Match>> perLeague) {
        StringBuilder sb = new StringBuilder("Last result per league\n");
        for (int i = 0; i < leagues.size(); i++) {
            sb.append("\n").append(leagues.get(i).code())
                    .append(" — ").append(leagues.get(i).apiName()).append("\n");
            List<FootyData.Match> ms = perLeague.get(i);
            if (ms.isEmpty()) {
                sb.append("  No past result in the feed right now.\n");
            }
            for (FootyData.Match m : ms) {
                sb.append(result(m)).append("\n");
            }
        }
        sb.append("\n").append(HONEST_NOTE).append("\n");
        return sb.toString();
    }

    public static String liveReport(List<FootyData.Match> allFeed, Instant now) {
        List<FootyData.Match> soccer = FootyData.soccerOnly(allFeed);
        StringBuilder sb = new StringBuilder("Live soccer now (TheSportsDB livescore feed)\n");
        if (soccer.isEmpty()) {
            sb.append("\n  No live soccer in the feed right now. The feed returned ")
                    .append(allFeed.size()).append(" events across other sports ")
                    .append("(it ignores league filters, so FootyPulse filters to soccer ")
                    .append("client-side) — when a game is on, it will show here.\n");
        } else {
            for (FootyData.Match m : soccer) {
                sb.append("\n  ").append(m.home()).append(" ").append(m.scoreLine())
                        .append(" ").append(m.away());
                if (m.progress() != null) {
                    sb.append("  ").append(m.progress()).append("'");
                } else if (m.status() != null) {
                    sb.append("  (").append(m.status()).append(")");
                }
                if (m.league() != null) {
                    sb.append("\n    ").append(m.league());
                }
                sb.append("\n");
            }
            sb.append("\n  Filtered from ").append(allFeed.size())
                    .append(" feed events across all sports.\n");
        }
        sb.append("\n").append(HONEST_NOTE).append("\n");
        return sb.toString();
    }

    public static String teamReport(FootyData.Team team, List<FootyData.Match> next,
                                    List<FootyData.Match> last, Instant now) {
        StringBuilder sb = new StringBuilder();
        sb.append(team.name());
        if (team.league() != null) {
            sb.append(" — ").append(team.league());
        }
        sb.append("\n");
        if (team.stadium() != null || team.country() != null) {
            sb.append("  ");
            if (team.stadium() != null) {
                sb.append(team.stadium());
            }
            if (team.country() != null) {
                if (team.stadium() != null) {
                    sb.append(", ");
                }
                sb.append(team.country());
            }
            sb.append("\n");
        }
        sb.append("\nNext fixture\n");
        if (next.isEmpty()) {
            sb.append("  No next fixture in the feed right now.\n");
        }
        for (FootyData.Match m : next) {
            sb.append(fixture(m, now)).append("\n");
        }
        sb.append("\nLast result\n");
        if (last.isEmpty()) {
            sb.append("  No past result in the feed right now.\n");
        }
        for (FootyData.Match m : last) {
            sb.append(result(m)).append("\n");
        }
        sb.append("\n").append(HONEST_NOTE).append("\n");
        return sb.toString();
    }

    // ---------------------------------------------------------------- json

    public static String matchesJson(String kind, List<League> leagues,
                                     List<List<FootyData.Match>> perLeague, Instant now) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\"kind\":\"").append(kind).append("\",\"leagues\":[");
        for (int i = 0; i < leagues.size(); i++) {
            if (i > 0) {
                sb.append(",");
            }
            League l = leagues.get(i);
            sb.append("{\"code\":\"").append(l.code())
                    .append("\",\"id\":").append(l.id())
                    .append(",\"name\":\"").append(Json.escape(l.apiName()))
                    .append("\",\"matches\":[");
            List<FootyData.Match> ms = perLeague.get(i);
            for (int j = 0; j < ms.size(); j++) {
                if (j > 0) {
                    sb.append(",");
                }
                sb.append(matchJson(ms.get(j), now));
            }
            sb.append("]}");
        }
        sb.append("],\"note\":\"").append(Json.escape(HONEST_NOTE)).append("\"}");
        return sb.toString();
    }

    public static String liveJson(List<FootyData.Match> allFeed, Instant now) {
        List<FootyData.Match> soccer = FootyData.soccerOnly(allFeed);
        StringBuilder sb = new StringBuilder();
        sb.append("{\"kind\":\"live\",\"feedEvents\":").append(allFeed.size())
                .append(",\"soccerEvents\":").append(soccer.size()).append(",\"matches\":[");
        for (int i = 0; i < soccer.size(); i++) {
            if (i > 0) {
                sb.append(",");
            }
            sb.append(matchJson(soccer.get(i), now));
        }
        sb.append("],\"note\":\"").append(Json.escape(HONEST_NOTE)).append("\"}");
        return sb.toString();
    }

    public static String leaguesJson() {
        StringBuilder sb = new StringBuilder("{\"kind\":\"leagues\",\"leagues\":[");
        for (int i = 0; i < League.ALL.size(); i++) {
            if (i > 0) {
                sb.append(",");
            }
            League l = League.ALL.get(i);
            sb.append("{\"code\":\"").append(l.code()).append("\",\"id\":").append(l.id())
                    .append(",\"name\":\"").append(Json.escape(l.apiName()))
                    .append("\",\"country\":\"").append(Json.escape(l.country())).append("\"}");
        }
        sb.append("],\"note\":\"").append(Json.escape(HONEST_NOTE)).append("\"}");
        return sb.toString();
    }

    public static String teamJson(FootyData.Team team, List<FootyData.Match> next,
                                  List<FootyData.Match> last, Instant now) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\"kind\":\"team\",\"team\":{\"id\":\"").append(Json.escape(nz(team.id())))
                .append("\",\"name\":\"").append(Json.escape(nz(team.name())))
                .append("\",\"league\":\"").append(Json.escape(nz(team.league())))
                .append("\"},\"next\":[");
        for (int i = 0; i < next.size(); i++) {
            if (i > 0) {
                sb.append(",");
            }
            sb.append(matchJson(next.get(i), now));
        }
        sb.append("],\"last\":[");
        for (int i = 0; i < last.size(); i++) {
            if (i > 0) {
                sb.append(",");
            }
            sb.append(matchJson(last.get(i), now));
        }
        sb.append("],\"note\":\"").append(Json.escape(HONEST_NOTE)).append("\"}");
        return sb.toString();
    }

    static String matchJson(FootyData.Match m, Instant now) {
        StringBuilder sb = new StringBuilder("{");
        field(sb, "home", m.home(), true);
        field(sb, "away", m.away(), false);
        field(sb, "league", m.league(), false);
        field(sb, "venue", m.venue(), false);
        field(sb, "round", m.round(), false);
        field(sb, "status", m.status(), false);
        field(sb, "progress", m.progress(), false);
        sb.append(",\"homeScore\":").append(m.homeScore() == null ? "null" : m.homeScore());
        sb.append(",\"awayScore\":").append(m.awayScore() == null ? "null" : m.awayScore());
        if (m.kickoffUtc() != null) {
            field(sb, "kickoffUtc", m.kickoffUtc().toString(), false);
            field(sb, "kickoffIst", FootyData.kickoffLabel(m.kickoffUtc()), false);
            field(sb, "countdown", FootyData.countdown(m.kickoffUtc(), now), false);
        } else {
            sb.append(",\"kickoffUtc\":null");
        }
        return sb.append("}").toString();
    }

    private static void field(StringBuilder sb, String key, String value, boolean first) {
        if (!first) {
            sb.append(",");
        }
        sb.append("\"").append(key).append("\":");
        if (value == null) {
            sb.append("null");
        } else {
            sb.append("\"").append(Json.escape(value)).append("\"");
        }
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }
}
