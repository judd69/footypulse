# FootyPulse

**Did my team win? What's live? When's next?** Every football weekend in India asks the same
three questions — and the answers live in three different apps. FootyPulse puts the
**Premier League and the ISL first**, with the I-League and Europe's big leagues beside them,
every kickoff in **IST**: live soccer scores, the next fixture with a countdown, and the last
result per league, plus team search. A Java CLI and a live dashboard, zero shipped dependencies.

- **Live demo:** https://judd69.github.io/footypulse/ *(repo creation + Pages flip pending — see below)*
- **Repository:** https://github.com/judd69/footypulse *(pending creation by Jude; this build is staged)*
- **Data:** [TheSportsDB](https://www.thesportsdb.com) public test key — credit to TheSportsDB
  for the feed and team badges.

## Honest data limits (read this first)

FootyPulse runs on TheSportsDB's public test key (`123`), verified live on 2026-12-30:

- The key returns **one next and one past event per league/team** — so each card shows the
  feed's next game, **not a full fixture list**. Nothing is padded or invented.
- The livescore feed **ignores league parameters and returns every sport** (325 events when
  snapshotted: basketball, ice hockey, baseball, American football, zero soccer that morning).
  FootyPulse filters to soccer client-side and says how many events it filtered.
- The standings endpoint returns an **empty body** on the test key, so there is
  **no standings table**.
- Scores are the **provider feed, not official timing**.
- If the API is unreachable, the CLI exits 1 with a clear error and the dashboard says so —
  **no sample scores, ever**.

## Leagues tracked

All nine ids verified live on 2026-12-30 (returned `strLeague` matches the name claimed):

| Code | League | TheSportsDB id |
| --- | --- | --- |
| EPL | English Premier League | 4328 |
| ISL | Indian Super League | 4791 |
| ILEAGUE | Indian Football League | 4797 |
| LALIGA | Spanish La Liga | 4335 |
| BUNDESLIGA | German Bundesliga | 4331 |
| SERIEA | Italian Serie A | 4332 |
| LIGUE1 | French Ligue 1 | 4334 |
| UCL | UEFA Champions League | 4480 |
| CHAMPIONSHIP | English League Championship | 4329 |

## Build

Requires JDK 21+. The JUnit jar is a test-only dependency (gitignored); download
`junit-platform-console-standalone-1.11.4.jar` into `lib/` first if it is missing.

```sh
./build.sh
```

This compiles, runs the JUnit 5 suite (fully offline on the `examples/` snapshots), and
packages `build/footypulse.jar`.

## Run

```sh
# Live (needs network; in a proxied sandbox also set https_proxy and keep the IPv6 flag)
java -Djava.net.preferIPv6Addresses=true -jar build/footypulse.jar next --league EPL
java -Djava.net.preferIPv6Addresses=true -jar build/footypulse.jar live
java -Djava.net.preferIPv6Addresses=true -jar build/footypulse.jar team East Bengal

# Offline replay of the saved 2026-12-30 snapshots
java -jar build/footypulse.jar --from-file examples next --league EPL
java -jar build/footypulse.jar --from-file examples results
java -jar build/footypulse.jar --from-file examples live
java -jar build/footypulse.jar --from-file examples team East Bengal

# Dashboard on localhost (the page fetches live data itself)
java -jar build/footypulse.jar --serve 8080
```

Commands: `next [--league CODE]`, `results [--league CODE]`, `live`, `leagues`,
`team <name>`. Global flags (`--json`, `--from-file DIR`, `--league CODE`, `--serve [port]`)
work before **or** after the subcommand. An unknown league exits non-zero and lists the valid
codes. Kickoffs are shown in IST (Asia/Kolkata) with UTC beside them — note the festive EPL
kickoff at 19:30 UTC is **01:00 IST the next morning**, and FootyPulse says so.

## Example output (real, from the saved snapshots)

Captured 2026-12-30 (IST morning) with `--from-file examples`; countdowns tick down from
whenever you run it, everything else is the snapshot verbatim.

```console
$ java -jar build/footypulse.jar --from-file examples next --league EPL
Next fixture per league (kickoff in IST)

EPL — English Premier League
  Manchester United vs Sunderland
    Thu 31 Dec 2026, 01:00 IST (19:30 UTC)  ·  in 16h 58m
    Old Trafford  ·  round 18  ·  English Premier League

Data: TheSportsDB public test key — one next + one past event per league, so this is the feed's next game, not a full fixture list. Scores are the provider feed, not official timing. No standings: that endpoint is empty on the test key.
```

```console
$ java -jar build/footypulse.jar --from-file examples results --league ISL
Last result per league

ISL — Indian Super League
  Goa 2-1 Mohun Bagan Super Giant  (FT)
    Tue 22 Dec 2026, 19:30 IST (14:00 UTC)
    Fatorda Stadium  ·  round 11  ·  Indian Super League

Data: TheSportsDB public test key — one next + one past event per league, so this is the feed's next game, not a full fixture list. Scores are the provider feed, not official timing. No standings: that endpoint is empty on the test key.
```

```console
$ java -jar build/footypulse.jar --from-file examples live
Live soccer now (TheSportsDB livescore feed)

  No live soccer in the feed right now. The feed returned 325 events across other sports (it ignores league filters, so FootyPulse filters to soccer client-side) — when a game is on, it will show here.

Data: TheSportsDB public test key — one next + one past event per league, so this is the feed's next game, not a full fixture list. Scores are the provider feed, not official timing. No standings: that endpoint is empty on the test key.
```

```console
$ java -jar build/footypulse.jar --from-file examples team East Bengal
East Bengal — Indian Super League
  Salt Lake Stadium, India

Next fixture
  East Bengal vs Odisha
    Sun 3 Jan 2027, 17:00 IST (11:30 UTC)  ·  in 4d 8h 58m
    Salt Lake Stadium  ·  round 11  ·  Indian Super League

Last result
  East Bengal 0-1 Punjab  (FT)
    Fri 4 Dec 2026, 19:30 IST (14:00 UTC)
    Salt Lake Stadium  ·  round 7  ·  Indian Super League

Data: TheSportsDB public test key — one next + one past event per league, so this is the feed's next game, not a full fixture list. Scores are the provider feed, not official timing. No standings: that endpoint is empty on the test key.
```

## Dashboard

`docs/index.html` is a single self-contained page (no external scripts, styles or fonts) that
calls TheSportsDB directly from the browser: tonight's/next-fixture hero with a ticking IST
countdown, a live-now soccer strip refreshing every 60 seconds (score figures morph in place
when they change), league cards with team badges, a league switcher with shareable
`?league=ISL` URLs, team search, and a favourite-team star stored in `localStorage`.
Partial failures show a banner naming the leagues that failed while the rest still render;
total failure shows an honest error with no sample data.

To publish: create the empty public repo `footypulse` (no README init), push this build, then
Settings → Pages → branch `main`, folder `/docs` → https://judd69.github.io/footypulse/

## Layout

- `src/footypulse/` — client library + CLI (hand-rolled JSON parser, proxy-aware
  `HttpClient`, `--serve` dashboard server, snapshot replay)
- `test/footypulse/` — JUnit 5 suite, offline on `examples/`
- `examples/` — verbatim TheSportsDB snapshots captured 2026-12-30
  (`next-<league>.json`, `past-<league>.json`, full mixed-sport `livescore.json`,
  team search/next/last for Manchester United and East Bengal)
- `docs/index.html` — the live dashboard

## License

MIT — see [LICENSE](LICENSE). Data and badges: TheSportsDB.
