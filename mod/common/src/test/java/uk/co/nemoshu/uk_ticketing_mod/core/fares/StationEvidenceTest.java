package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.testing.FareDataFixtures;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class StationEvidenceTest {
    @ParameterizedTest(name = "station identifier {index}")
    @ValueSource(strings = {"P", "P, West", "P;West", " P ", "P%2C West", "P[West]", "P|West", "南\"\\\n"})
    void eachIdentifierRemainsOneStationInItsOwnGroup(String id) {
        var stations = Set.of(new StationId(id), new StationId("Q"));
        var groups = List.of(stations, Set.of(new StationId("E")));
        assertEquals(stations, StationEvidence.stations(StationEvidence.encodeStations(stations)));
        assertEquals(groups, StationEvidence.groups(StationEvidence.encodeGroups(groups)));
    }

    @Test
    void legacyGroupsRemainReadable() {
        assertEquals(List.of(Set.of(new StationId("P%2CQ")), Set.of(new StationId("Q"), new StationId("E"))),
                StationEvidence.groups("[P%2CQ];[E, Q]"));
        assertEquals(List.of(), StationEvidence.groups("[]"));
    }

    @Test
    void pathComponentsCannotIntroduceStepsOrChangeAnInterchangeEndpoint() {
        assertNotEquals(FareMetadata.component("x|S:y"), FareMetadata.component("x") + "|S:y");
        assertNotEquals(FareMetadata.component("a>b") + ">c", "a>" + FareMetadata.component("b>c"));
        assertNotEquals(FareMetadata.component("x%7Cy"), FareMetadata.component("x|y"));
    }

    @Test
    void twoStationPairsWithTheSamePrintedArrowSequenceHaveSeparateOverrides() {
        var data = JsonParser.parseString(FareDataFixtures.BASE_SNAPSHOT).getAsJsonObject();
        data.remove("travelcardProducts");
        for (String id : List.of("A->P", "P->B")) {
            var station = JsonParser.parseString("{\"zones\":[2]}").getAsJsonObject();
            station.addProperty("id", id);
            station.addProperty("name", id);
            data.getAsJsonArray("stations").add(station);
        }
        data.add("maximumJourneyTimeOverrides", JsonParser.parseString("""
                [{"origin":"A->P","destination":"B","timeCategory":"WEEKDAY_DAYTIME",
                  "durationSeconds":4200,"reason":"first pair"},
                 {"origin":"A","destination":"P->B","timeCategory":"WEEKDAY_DAYTIME",
                  "durationSeconds":4800,"reason":"second pair"}]
                """));
        var index = new FareDataJsonCodec().decodeStrictAdminSubmission(data).index();
        assertEquals(2, index.maximumJourneyTimeOverridesByPair().size());
        assertEquals(1, index.maximumJourneyTimeOverridesByPair()
                .get(new FareRoutePairKey(new StationId("A->P"), new StationId("B"))).size());
    }
}
