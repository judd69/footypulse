package footypulse;

import java.io.IOException;
import java.net.Authenticator;
import java.net.InetSocketAddress;
import java.net.PasswordAuthentication;
import java.net.ProxySelector;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

/**
 * Live client for TheSportsDB (https://www.thesportsdb.com) on the
 * provider's public test key {@code 123}. Every endpoint used here was
 * verified live (HTTP 200, CORS {@code *}) on 2026-12-30.
 *
 * <p>Honest limits of the test key, stated in the product: ONE next and
 * ONE past event per league/team; the livescore feed returns all sports
 * and ignores league parameters (filtered client-side); the standings
 * endpoint returns an empty body, so FootyPulse ships no standings.
 *
 * <p>FootyPulse never invents scores: on a network or HTTP failure the
 * caller gets a {@link FootyException} and the CLI exits 1 with a clear
 * message. Replay saved snapshots with {@code --from-file} instead.
 *
 * <p>Proxy: on a normal machine this connects directly. In a sandboxed
 * environment that requires an egress proxy, set the standard
 * {@code https_proxy} environment variable and the client routes through
 * it with proxy authentication (same pattern as PitWall's F1Client /
 * ChessPulse's LichessClient). Run with
 * {@code -Djava.net.preferIPv6Addresses=true} in such sandboxes.
 */
public final class SportsDbClient implements DataSource {

    public static final String BASE = "https://www.thesportsdb.com/api/v1/json/123";
    public static final String USER_AGENT = "FootyPulse/1.0 (Java)";

    private final HttpClient http;
    private final String base;

    public SportsDbClient() {
        this(buildClient(), BASE);
    }

    /** For tests: inject a client and/or a stub base URL. */
    SportsDbClient(HttpClient http, String base) {
        this.http = http;
        this.base = base;
    }

    /** Thrown when data cannot be obtained (network down, bad response, bad snapshot). */
    public static final class FootyException extends Exception {
        private final int status;

        public FootyException(int status, String message) {
            super(message);
            this.status = status;
        }

        public FootyException(String message, Throwable cause) {
            super(message, cause);
            this.status = 0;
        }

        public int status() {
            return status;
        }
    }

    static HttpClient buildClient() {
        HttpClient.Builder builder = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(15));
        String proxyEnv = System.getenv("https_proxy");
        if (proxyEnv == null || proxyEnv.isBlank()) {
            proxyEnv = System.getenv("HTTPS_PROXY");
        }
        if (proxyEnv == null || proxyEnv.isBlank()) {
            proxyEnv = System.getenv("http_proxy");
        }
        if (proxyEnv != null && !proxyEnv.isBlank()) {
            try {
                URI proxyUri = URI.create(proxyEnv);
                String host = proxyUri.getHost();
                int port = proxyUri.getPort();
                if (host != null && port > 0) {
                    builder.proxy(ProxySelector.of(new InetSocketAddress(host, port)));
                    String userInfo = proxyUri.getUserInfo();
                    if (userInfo != null && userInfo.contains(":")) {
                        String user = userInfo.substring(0, userInfo.indexOf(':'));
                        String pass = userInfo.substring(userInfo.indexOf(':') + 1);
                        Authenticator.setDefault(new Authenticator() {
                            @Override
                            protected PasswordAuthentication getPasswordAuthentication() {
                                if (getRequestorType() == RequestorType.PROXY) {
                                    return new PasswordAuthentication(user, pass.toCharArray());
                                }
                                return null;
                            }
                        });
                    }
                }
            } catch (IllegalArgumentException e) {
                System.err.println("FootyPulse: ignoring invalid proxy env: " + e.getMessage());
            }
        }
        return builder.build();
    }

    // ------------------------------------------------------------ endpoints

    @Override
    public List<FootyData.Match> next(League league) throws FootyException {
        return FootyData.parseMatches(get(base + "/eventsnextleague.php?id=" + league.id()));
    }

    @Override
    public List<FootyData.Match> past(League league) throws FootyException {
        return FootyData.parseMatches(get(base + "/eventspastleague.php?id=" + league.id()));
    }

    @Override
    public List<FootyData.Match> livescore() throws FootyException {
        return FootyData.parseMatches(get(base + "/livescore.php"));
    }

    @Override
    public List<FootyData.Team> searchTeams(String name) throws FootyException {
        String q = URLEncoder.encode(name, StandardCharsets.UTF_8);
        return FootyData.parseTeams(get(base + "/searchteams.php?t=" + q));
    }

    @Override
    public List<FootyData.Match> teamNext(String teamId) throws FootyException {
        return FootyData.parseMatches(get(base + "/eventsnext.php?id=" + teamId));
    }

    @Override
    public List<FootyData.Match> teamLast(String teamId) throws FootyException {
        return FootyData.parseMatches(get(base + "/eventslast.php?id=" + teamId));
    }

    // ----------------------------------------------------------------- http

    String get(String url) throws FootyException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/json")
                .timeout(Duration.ofSeconds(20))
                .GET()
                .build();
        try {
            HttpResponse<String> response =
                    http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200) {
                throw new FootyException(response.statusCode(),
                        "TheSportsDB returned HTTP " + response.statusCode() + " for " + url
                                + " — FootyPulse will not invent scores. "
                                + "Try again, or replay snapshots with --from-file examples.");
            }
            String body = response.body();
            if (body == null || body.isBlank()) {
                throw new FootyException(response.statusCode(),
                        "TheSportsDB returned an empty body for " + url
                                + " — no data to show, and FootyPulse will not invent any.");
            }
            return body;
        } catch (IOException e) {
            throw new FootyException(
                    "Could not reach TheSportsDB (" + e.getMessage() + "). "
                            + "FootyPulse will not invent scores — check your connection, "
                            + "or replay snapshots with --from-file examples.", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new FootyException("Request to TheSportsDB was interrupted.", e);
        }
    }
}
