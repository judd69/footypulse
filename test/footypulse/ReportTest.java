package footypulse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ReportTest {

    private static FootyData.Match eplNext() {
        return FootyData.parseMatches(TestUtil.snapshot("next-epl.json")).get(0);
    }

    @Test
    void fixtureBlockHasIstCountdownVenueRound() {
        String s = Report.fixture(eplNext(), TestUtil.NOW);
        assertTrue(s.contains("Manchester United vs Sunderland"));
        assertTrue(s.contains("01:00 IST (19:30 UTC)"));
        assertTrue(s.contains("in 17h 08m"));
        assertTrue(s.contains("Old Trafford"));
        assertTrue(s.contains("round 18"));
    }

    @Test
    void resultBlockHasScoreAndStatus() {
        FootyData.Match m = FootyData.parseMatches(TestUtil.snapshot("past-isl.json")).get(0);
        String s = Report.result(m);
        assertTrue(s.contains("Goa 2-1 Mohun Bagan Super Giant"));
        assertTrue(s.contains("(FT)"));
        assertTrue(s.contains("Fatorda Stadium"));
    }

    @Test
    void emptyNextSaysNoFixtureNotInvented() {
        String s = Report.nextReport(List.of(League.ALL.get(0)), List.of(List.of()), TestUtil.NOW);
        assertTrue(s.contains("No next fixture in the feed right now."));
    }

    @Test
    void emptyResultsSaysNoResult() {
        String s = Report.resultsReport(List.of(League.ALL.get(1)), List.of(List.of()));
        assertTrue(s.contains("No past result in the feed right now."));
    }

    @Test
    void liveReportWithSoccerGame() {
        String json = "{\"livescore\":[{\"strSport\":\"Soccer\",\"strLeague\":\"English Premier League\","
                + "\"strHomeTeam\":\"Arsenal\",\"strAwayTeam\":\"Chelsea\","
                + "\"intHomeScore\":\"2\",\"intAwayScore\":\"1\",\"strProgress\":\"67\"},"
                + "{\"strSport\":\"Basketball\",\"strHomeTeam\":\"X\",\"strAwayTeam\":\"Y\"}]}";
        String s = Report.liveReport(FootyData.parseMatches(json), TestUtil.NOW);
        assertTrue(s.contains("Arsenal 2-1 Chelsea"));
        assertTrue(s.contains("67'"));
        assertTrue(s.contains("Filtered from 2 feed events"));
    }

    @Test
    void matchesJsonIsValidJsonWithIst() {
        String s = Report.matchesJson("next", List.of(League.ALL.get(1)),
                List.of(FootyData.parseMatches(TestUtil.snapshot("next-isl.json"))), TestUtil.NOW);
        Map<String, Object> root = Json.obj(Json.parse(s));
        assertEquals("next", Json.str(root.get("kind")));
        List<Object> leagues = Json.arr(root.get("leagues"));
        Map<String, Object> isl = Json.obj(leagues.get(0));
        assertEquals("ISL", Json.str(isl.get("code")));
        Map<String, Object> match = Json.obj(Json.arr(isl.get("matches")).get(0));
        assertEquals("East Bengal", Json.str(match.get("home")));
        assertTrue(Json.str(match.get("kickoffIst")).contains("17:00 IST"));
        assertEquals("in 4d 9h 08m", Json.str(match.get("countdown")));
    }

    @Test
    void leaguesJsonIsValidAndComplete() {
        Map<String, Object> root = Json.obj(Json.parse(Report.leaguesJson()));
        assertEquals(9, Json.arr(root.get("leagues")).size());
    }

    @Test
    void teamJsonIsValid() {
        FootyData.Team team = FootyData.parseTeams(
                TestUtil.snapshot("team-search-east-bengal.json")).get(0);
        String s = Report.teamJson(team,
                FootyData.parseMatches(TestUtil.snapshot("team-next-139439.json")),
                FootyData.parseMatches(TestUtil.snapshot("team-last-139439.json")),
                TestUtil.NOW);
        Map<String, Object> root = Json.obj(Json.parse(s));
        assertEquals("team", Json.str(root.get("kind")));
        assertEquals(1, Json.arr(root.get("next")).size());
        assertEquals(1, Json.arr(root.get("last")).size());
    }

    @Test
    void honestNoteStatesLimits() {
        assertTrue(Report.HONEST_NOTE.contains("one next + one past event per league"));
        assertTrue(Report.HONEST_NOTE.contains("not official timing"));
        assertTrue(Report.HONEST_NOTE.contains("No standings"));
    }

    @Test
    void jsonEscapesSpecialCharactersInNames() {
        FootyData.Match m = new FootyData.Match("1", "4328", "League \"X\"", "Soccer",
                "A \"quoted\" FC", "B\\C", null, null, null, null, null, null, null, null, null);
        String s = Report.matchJson(m, TestUtil.NOW);
        Map<String, Object> parsed = Json.obj(Json.parse(s));
        assertEquals("A \"quoted\" FC", Json.str(parsed.get("home")));
        assertEquals("B\\C", Json.str(parsed.get("away")));
    }
}
