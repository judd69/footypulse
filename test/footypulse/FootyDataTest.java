package footypulse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Offline parsing tests on the verbatim 2026-12-30 snapshots. */
class FootyDataTest {

    @Test
    void eplNextIsManUtdVsSunderlandTonight() {
        List<FootyData.Match> ms = FootyData.parseMatches(TestUtil.snapshot("next-epl.json"));
        assertEquals(1, ms.size(), "test key returns ONE next event per league");
        FootyData.Match m = ms.get(0);
        assertEquals("Manchester United", m.home());
        assertEquals("Sunderland", m.away());
        assertEquals("English Premier League", m.league());
        assertEquals("Old Trafford", m.venue());
        assertEquals("18", m.round());
        assertEquals(Instant.parse("2026-12-30T19:30:00Z"), m.kickoffUtc());
        assertFalse(m.hasScore());
    }

    @Test
    void eplPastIsEvertonNilNilCity() {
        FootyData.Match m = FootyData.parseMatches(TestUtil.snapshot("past-epl.json")).get(0);
        assertEquals("Everton", m.home());
        assertEquals("Manchester City", m.away());
        assertEquals(0, m.homeScore());
        assertEquals(0, m.awayScore());
        assertEquals("0-0", m.scoreLine());
        assertEquals("Hill Dickinson Stadium", m.venue());
    }

    @Test
    void islNextIsEastBengalVsOdishaAtSaltLake() {
        FootyData.Match m = FootyData.parseMatches(TestUtil.snapshot("next-isl.json")).get(0);
        assertEquals("East Bengal", m.home());
        assertEquals("Odisha", m.away());
        assertEquals("Indian Super League", m.league());
        assertEquals("Salt Lake Stadium", m.venue());
        assertEquals("11", m.round());
    }

    @Test
    void islPastIsGoaTwoOneMohunBagan() {
        FootyData.Match m = FootyData.parseMatches(TestUtil.snapshot("past-isl.json")).get(0);
        assertEquals("Goa", m.home());
        assertEquals("Mohun Bagan Super Giant", m.away());
        assertEquals("2-1", m.scoreLine());
        assertEquals("Fatorda Stadium", m.venue());
    }

    @Test
    void ileagueApiNameIsIndianFootballLeague() {
        FootyData.Match m = FootyData.parseMatches(TestUtil.snapshot("next-ileague.json")).get(0);
        assertEquals("Indian Football League", m.league());
        assertEquals("Chanmari", m.home());
        assertEquals("Real Kashmir", m.away());
    }

    @Test
    void everyLeagueSnapshotMatchesItsClaimedName() {
        for (League l : League.ALL) {
            FootyData.Match next = FootyData.parseMatches(
                    TestUtil.snapshot("next-" + l.slug() + ".json")).get(0);
            FootyData.Match past = FootyData.parseMatches(
                    TestUtil.snapshot("past-" + l.slug() + ".json")).get(0);
            assertEquals(l.apiName(), next.league(), l.code() + " next strLeague");
            assertEquals(l.apiName(), past.league(), l.code() + " past strLeague");
            assertEquals(String.valueOf(l.id()), next.leagueId(), l.code() + " id");
        }
    }

    @Test
    void badgesComeFromTheFeed() {
        FootyData.Match m = FootyData.parseMatches(TestUtil.snapshot("next-epl.json")).get(0);
        assertTrue(m.homeBadge().startsWith("https://r2.thesportsdb.com/"));
        assertTrue(m.awayBadge().startsWith("https://r2.thesportsdb.com/"));
    }

    @Test
    void livescoreIsMixedSportAndSoccerFilterWorks() {
        List<FootyData.Match> feed = FootyData.parseMatches(TestUtil.snapshot("livescore.json"));
        assertTrue(feed.size() > 100, "verbatim feed, got " + feed.size());
        assertTrue(feed.stream().anyMatch(m -> !"Soccer".equals(m.sport())),
                "feed ignores league params and returns all sports");
        List<FootyData.Match> soccer = FootyData.soccerOnly(feed);
        assertTrue(soccer.stream().allMatch(FootyData.Match::isSoccer));
        // Snapshot taken 2026-12-30 morning IST: basketball/ice hockey, no soccer.
        assertEquals(0, soccer.size());
    }

    @Test
    void soccerFilterKeepsOnlySoccerFromSyntheticFeed() {
        String json = "{\"livescore\":["
                + "{\"strSport\":\"Soccer\",\"strHomeTeam\":\"A\",\"strAwayTeam\":\"B\"},"
                + "{\"strSport\":\"Basketball\",\"strHomeTeam\":\"C\",\"strAwayTeam\":\"D\"},"
                + "{\"strSport\":\"Ice Hockey\",\"strHomeTeam\":\"E\",\"strAwayTeam\":\"F\"}]}";
        List<FootyData.Match> soccer = FootyData.soccerOnly(FootyData.parseMatches(json));
        assertEquals(1, soccer.size());
        assertEquals("A", soccer.get(0).home());
    }

    @Test
    void nullEventListParsesToEmpty() {
        assertTrue(FootyData.parseMatches("{\"events\":null}").isEmpty());
        assertTrue(FootyData.parseMatches("{\"results\":null}").isEmpty());
        assertTrue(FootyData.parseTeams("{\"teams\":null}").isEmpty());
    }

    @Test
    void teamSearchFindsManchesterUnited() {
        List<FootyData.Team> teams =
                FootyData.parseTeams(TestUtil.snapshot("team-search-manchester-united.json"));
        assertEquals(1, teams.size());
        assertEquals("133612", teams.get(0).id());
        assertEquals("Manchester United", teams.get(0).name());
        assertEquals("Old Trafford", teams.get(0).stadium());
    }

    @Test
    void teamLastUsesResultsKey() {
        FootyData.Match m = FootyData.parseMatches(TestUtil.snapshot("team-last-133612.json")).get(0);
        assertEquals("Manchester United", m.home());
        assertEquals("Nottingham Forest", m.away());
        assertEquals("2-0", m.scoreLine());
    }

    @Test
    void missingScoresStayNullNotZero() {
        FootyData.Match m = FootyData.parseMatches(
                "{\"events\":[{\"strHomeTeam\":\"A\",\"strAwayTeam\":\"B\"}]}").get(0);
        assertNull(m.homeScore());
        assertEquals("vs", m.scoreLine());
        assertNull(m.kickoffUtc());
    }

    @Test
    void kickoffFallsBackToDatePlusTime() {
        FootyData.Match m = FootyData.parseMatches(
                "{\"events\":[{\"dateEvent\":\"2027-01-03\",\"strTime\":\"11:30:00\"}]}").get(0);
        assertEquals(Instant.parse("2027-01-03T11:30:00Z"), m.kickoffUtc());
    }

    // ------------------------------------------------------------ IST/time

    @Test
    void eastBengalKickoffIs1700Ist() {
        FootyData.Match m = FootyData.parseMatches(TestUtil.snapshot("next-isl.json")).get(0);
        assertEquals("Sun 3 Jan 2027, 17:00 IST (11:30 UTC)",
                FootyData.kickoffLabel(m.kickoffUtc()));
    }

    @Test
    void manUtdKickoffCrossesMidnightInIst() {
        FootyData.Match m = FootyData.parseMatches(TestUtil.snapshot("next-epl.json")).get(0);
        // 19:30 UTC on 30 Dec is 01:00 IST on 31 Dec — the label must say so.
        assertEquals("Thu 31 Dec 2026, 01:00 IST (19:30 UTC)",
                FootyData.kickoffLabel(m.kickoffUtc()));
        assertEquals("Thu 31 Dec 2026", FootyData.istDay(m.kickoffUtc()));
    }

    @Test
    void kickoffLabelHandlesNull() {
        assertEquals("kickoff time not in feed", FootyData.kickoffLabel(null));
        assertEquals("", FootyData.countdown(null, TestUtil.NOW));
    }

    @Test
    void countdownDaysHoursMinutes() {
        Instant kickoff = Instant.parse("2027-01-03T11:30:00Z");
        assertEquals("in 4d 9h 08m", FootyData.countdown(kickoff, TestUtil.NOW));
    }

    @Test
    void countdownHoursOnly() {
        Instant kickoff = Instant.parse("2026-12-30T19:30:00Z");
        assertEquals("in 17h 08m", FootyData.countdown(kickoff, TestUtil.NOW));
    }

    @Test
    void countdownMinutesOnly() {
        assertEquals("in 42m", FootyData.countdown(
                TestUtil.NOW.plusSeconds(42 * 60), TestUtil.NOW));
    }

    @Test
    void countdownUnderAMinute() {
        assertEquals("kicks off in under a minute", FootyData.countdown(
                TestUtil.NOW.plusSeconds(30), TestUtil.NOW));
    }

    @Test
    void countdownAfterKickoff() {
        assertEquals("kicked off 2h 05m ago", FootyData.countdown(
                TestUtil.NOW.minusSeconds(2 * 3600 + 5 * 60), TestUtil.NOW));
    }

    @Test
    void leagueLookupByCodeAndAlias() {
        assertEquals(4328, League.byCode("EPL").orElseThrow().id());
        assertEquals(4328, League.byCode("premier-league").orElseThrow().id());
        assertEquals(4791, League.byCode("isl").orElseThrow().id());
        assertEquals(4797, League.byCode("i-league").orElseThrow().id());
        assertEquals(4480, League.byCode("Champions League").orElseThrow().id());
        assertTrue(League.byCode("NOPE").isEmpty());
        assertTrue(League.byCode(null).isEmpty());
    }

    @Test
    void nineLeaguesTrackedEplAndIslFirst() {
        assertEquals(9, League.ALL.size());
        assertEquals("EPL", League.ALL.get(0).code());
        assertEquals("ISL", League.ALL.get(1).code());
        assertTrue(League.validCodes().contains("EPL"));
        assertTrue(League.validCodes().contains("CHAMPIONSHIP"));
    }

    @Test
    void slugifyTeamNamesForSnapshots() {
        assertEquals("manchester-united", SnapshotStore.slugify("Manchester United"));
        assertEquals("east-bengal", SnapshotStore.slugify("  East  Bengal "));
    }
}
