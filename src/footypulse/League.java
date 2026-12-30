package footypulse;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * A league FootyPulse tracks. Every id below was verified live against
 * TheSportsDB on 2026-12-30: eventsnextleague / eventspastleague for the
 * id returned events whose strLeague matches {@code apiName} exactly.
 * EPL + ISL lead; the India angle (ISL, I-League) comes before Europe's
 * other big leagues in listing order.
 */
public record League(String code, int id, String apiName, String country) {

    public static final List<League> ALL = List.of(
            new League("EPL", 4328, "English Premier League", "England"),
            new League("ISL", 4791, "Indian Super League", "India"),
            new League("ILEAGUE", 4797, "Indian Football League", "India"),
            new League("LALIGA", 4335, "Spanish La Liga", "Spain"),
            new League("BUNDESLIGA", 4331, "German Bundesliga", "Germany"),
            new League("SERIEA", 4332, "Italian Serie A", "Italy"),
            new League("LIGUE1", 4334, "French Ligue 1", "France"),
            new League("UCL", 4480, "UEFA Champions League", "Europe"),
            new League("CHAMPIONSHIP", 4329, "English League Championship", "England"));

    /** Snapshot filename stem, e.g. "epl" -> examples/next-epl.json. */
    public String slug() {
        return code.toLowerCase(Locale.ROOT);
    }

    /** Case-insensitive lookup by code or common alias ("premier-league", "i-league", ...). */
    public static Optional<League> byCode(String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        String key = raw.trim().toUpperCase(Locale.ROOT).replaceAll("[\\s_-]+", "");
        return ALL.stream()
                .filter(l -> l.code().equals(key) || aliases(l).contains(key))
                .findFirst();
    }

    private static List<String> aliases(League l) {
        return switch (l.code()) {
            case "EPL" -> List.of("PREMIERLEAGUE", "ENGLISHPREMIERLEAGUE", "PL");
            case "ISL" -> List.of("INDIANSUPERLEAGUE");
            case "ILEAGUE" -> List.of("INDIANFOOTBALLLEAGUE", "IFL");
            case "LALIGA" -> List.of("SPANISHLALIGA", "LALIGAES");
            case "BUNDESLIGA" -> List.of("GERMANBUNDESLIGA");
            case "SERIEA" -> List.of("ITALIANSERIEA");
            case "LIGUE1" -> List.of("FRENCHLIGUE1");
            case "UCL" -> List.of("CHAMPIONSLEAGUE", "UEFACHAMPIONSLEAGUE");
            case "CHAMPIONSHIP" -> List.of("ENGLISHLEAGUECHAMPIONSHIP", "EFLCHAMPIONSHIP");
            default -> List.of();
        };
    }

    public static String validCodes() {
        StringBuilder sb = new StringBuilder();
        for (League l : ALL) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(l.code());
        }
        return sb.toString();
    }
}
