package uk.co.nemoshu.uk_ticketing_mod.web.service;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RailwayClock;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.JsonFareDataSnapshotStore;
import uk.co.nemoshu.uk_ticketing_mod.testing.FareDataFixtures;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminIdentifierList;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminValidationMessage;

import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdminWholeIdentifierTest {
    @ParameterizedTest
    @ValueSource(strings = {"P", "P, West", "P;West", " P ", "P%2C West", "P[West]", "P|West", "South \"A\"\\B"})
    void savingAnUnchangedStationGroupKeepsOneMember(String id, @TempDir Path data) {
        var input = JsonParser.parseString(FareDataFixtures.BASE_SNAPSHOT).getAsJsonObject();
        input.remove("travelcardProducts");
        for (String stationId : List.of(id, "West")) {
            if (!stationId.equals("P")) {
                var station = JsonParser.parseString("{\"zones\":[2]}").getAsJsonObject();
                station.addProperty("id", stationId);
                station.addProperty("name", "Stop " + stationId);
                input.getAsJsonArray("stations").add(station);
            }
        }
        var members = input.getAsJsonArray("stationGroups").get(0).getAsJsonObject().getAsJsonArray("stations");
        members.remove(0);
        members.add(id);
        new JsonFareDataSnapshotStore(data).publish(input.toString());
        var drafts = new AdminFareDataDraftService(data, new RailwayClock());
        var now = Instant.parse("2026-06-17T09:00:00Z");
        String draft = drafts.createDraftFromSnapshot("2026-01-01", "Test", now).draftId();
        var group = drafts.draftStationGroups(draft).get(0);
        var result = drafts.upsertStationGroup(draft, group.groupId(), group.purpose(), group.stationIdsText(), now);
        assertTrue(result.accepted(), result.messages().toString());
        assertEquals(members, drafts.draft(draft).orElseThrow().snapshotCopy()
                .getAsJsonArray("stationGroups").get(0).getAsJsonObject().getAsJsonArray("stations"));
    }

    @Test
    void aPipeInTheScaleCannotSelectARowWithAPipeInTheDiscount(@TempDir Path data) {
        var input = JsonParser.parseString(FareDataFixtures.BASE_SNAPSHOT).getAsJsonObject();
        input.remove("travelcardProducts");
        input.getAsJsonArray("fareScales").add(JsonParser.parseString("""
                {"id":"tfl_lu|extra","name":"Extra","family":"CURRENT_Z1_9"}
                """));
        new JsonFareDataSnapshotStore(data).publish(input.toString());
        var drafts = new AdminFareDataDraftService(data, new RailwayClock());
        var now = Instant.parse("2026-06-17T09:00:00Z");
        String draft = drafts.createDraftFromSnapshot("2026-01-01", "Test", now).draftId();
        var first = drafts.upsertFareTableEntry(draft, "", "1,2", "tfl_lu|extra", "test", "PEAK", "201", now);
        var second = drafts.upsertFareTableEntry(draft, "", "1,2", "tfl_lu", "extra|test", "PEAK", "202", now);
        assertTrue(first.accepted(), first.messages().toString());
        assertTrue(second.accepted(), second.messages().toString());
        for (var result : List.of(first, second)) {
            var entry = result.value().orElseThrow();
            assertEquals(entry, drafts.draftFareTableEntry(draft, entry.rowKey()).orElseThrow());
        }
    }

    @Test
    void mixedInputKeepsOldSeparatorsAndQuotedValues() {
        var errors = new ArrayList<AdminValidationMessage>();
        assertEquals(List.of("A", "B", "P, West", "Q"), AdminIdentifierList.parse("Q B, \"P, West\", A", "ids", errors));
        assertTrue(errors.isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"A, \"B", "A, \"B\"C", "\" \"", "\"invalid\\q\""})
    void invalidQuotingCannotSaveAPartialList(String text) {
        var errors = new ArrayList<AdminValidationMessage>();
        assertTrue(AdminIdentifierList.parse(text, "stationIds", errors).isEmpty());
        assertFalse(errors.isEmpty());
        assertEquals("stationIds", errors.get(0).path());
    }
}
