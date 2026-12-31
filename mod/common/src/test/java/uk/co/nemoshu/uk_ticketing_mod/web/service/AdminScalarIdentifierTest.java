package uk.co.nemoshu.uk_ticketing_mod.web.service;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RailwayClock;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.JsonFareDataSnapshotStore;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonValidationDeviceConfigurationRepository;
import uk.co.nemoshu.uk_ticketing_mod.testing.FareDataFixtures;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminIdentifierList;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminSubmissionResult;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdminScalarIdentifierTest {
    private static final Instant NOW = Instant.parse("2026-06-17T09:00:00Z");

    private static <T> T saved(AdminSubmissionResult<T> result) {
        assertTrue(result.accepted(), () -> result.messages().toString());
        return result.value().orElseThrow();
    }

    @ParameterizedTest
    @ValueSource(strings = {"P", "P, West", "P;West", " P ", "P%2C West", "P[West]", "P|West", "P+West", "50%", "南"})
    void scalarReferencesSurviveSavingAndReopening(String id, @TempDir Path data) {
        var input = JsonParser.parseString(FareDataFixtures.withScheduleCase19AlternativeWithoutPartialMjts()).getAsJsonObject();
        input.remove("travelcardProducts");
        new JsonFareDataSnapshotStore(data).publish(input.toString());
        var drafts = new AdminFareDataDraftService(data, new RailwayClock());
        String draft = drafts.createDraftFromSnapshot("2026-01-01", "Check", NOW).draftId();
        if (!id.equals("P")) {
            saved(drafts.upsertStation(draft, id, "Different station", "2", NOW));
            assertEquals("Station P", drafts.draftStation(draft, "P").orElseThrow().displayName());
        }

        networkReferences(drafts, draft, id, data);
        faresAndCharges(drafts, draft, id);
        routes(drafts, draft, id);
        caps(drafts, draft, id);
    }

    private static void networkReferences(AdminFareDataDraftService drafts, String draft, String id, Path data) {
        String token = AdminIdentifierList.token(id);
        saved(drafts.upsertStationGroup(draft, id, "CAP_APPLICABILITY", token, NOW));
        assertEquals(id, drafts.draftStationGroup(draft, id).orElseThrow().groupId());
        saved(drafts.upsertNetworkNode(draft, "", id, id, "PLATFORM_GROUP", true, NOW));
        var node = drafts.draftNetworkNode(draft, id).orElseThrow();
        assertEquals(id, node.nodeId());
        assertEquals(id, node.stationId());
        saved(drafts.upsertOsiLink(draft, "", id, id, "Q", "", "", true,
                "1200", "1", true, token, true, new JsonValidationDeviceConfigurationRepository(data.resolve("devices.json")), NOW));
        var link = drafts.draftOsiLink(draft, id).orElseThrow();
        assertEquals(id, link.osiId());
        assertEquals(id, link.fromStationId());
        saved(drafts.upsertTransferEdge(draft, id, "Platform", id, "P-nr", false, false, "1", true, NOW));
        saved(drafts.upsertPinkReader(draft, id, id, id, token, true, NOW));
        var reader = drafts.draftPinkReaders(draft).stream().filter(row -> row.readerId().equals(id)).findFirst().orElseThrow();
        assertEquals(id, reader.stationId());
        assertEquals(id, reader.demonstratesStationId());
        assertEquals(List.of(id), reader.transferEdgeIds());
        saved(drafts.upsertServiceEdge(draft, id, "A-lu", id, true, id, "1,2", "1,2", "1", token, true, NOW));
        var edge = drafts.draftServiceEdges(draft).stream().filter(row -> row.edgeId().equals(id)).findFirst().orElseThrow();
        assertEquals(id, edge.toNodeId());
        assertEquals(id, edge.serviceGroup());
    }

    private static void faresAndCharges(AdminFareDataDraftService drafts, String draft, String id) {
        String token = AdminIdentifierList.token(id);
        saved(drafts.upsertFareScale(draft, id, "Scale", "CURRENT_Z1_9", NOW));
        saved(drafts.upsertFareScaleRule(draft, id, id, "50", token, token, token, NOW));
        assertEquals(id, drafts.draftFareScaleRule(draft, id).orElseThrow().fareScaleId());
        var fare = saved(drafts.upsertFareTableEntry(draft, "", "1,2", id, id, "PEAK", "201", NOW));
        var table = drafts.draftFareTableEntry(draft, fare.rowKey()).orElseThrow();
        assertEquals(id, table.fareScaleId());
        assertEquals(id, table.discount());
        var pair = saved(drafts.upsertStationPairFare(draft, "", id, id, "A", id, "PEAK", "210", NOW));
        var reopened = drafts.draftStationPairFare(draft, pair.rowKey()).orElseThrow();
        assertEquals(id, reopened.fareId());
        assertEquals(id, reopened.originStationId());
        assertEquals(id, reopened.discount());
        var bus = saved(drafts.upsertBusTramFare(draft, "", "BUS", id, "120", NOW));
        assertEquals(id, drafts.draftBusTramFare(draft, bus.rowKey()).orElseThrow().discount());
        var charge = saved(drafts.upsertEntryCharge(draft, "", id, id, "PEAK", "850", "175", NOW));
        assertEquals(id, drafts.draftEntryCharge(draft, charge.rowKey()).orElseThrow().stationId());
        var exit = saved(drafts.upsertNoEntryExitCharge(draft, "", id, id, "PEAK", "850", "175", NOW));
        assertEquals(id, drafts.draftNoEntryExitCharge(draft, exit.rowKey()).orElseThrow().discount());
        var timing = saved(drafts.upsertMjtOverride(draft, id, "A", "WEEKDAY_DAYTIME", "120", "Time", NOW));
        assertEquals(id, drafts.draftMjtOverride(draft, timing.rowKey()).orElseThrow().originStationId());
        var extra = saved(drafts.upsertMjtExtraChunks(draft, "A", id, "2", "Time", NOW));
        assertEquals(id, drafts.draftMjtExtraChunks(draft, extra.rowKey()).orElseThrow().destinationStationId());
    }

    private static void routes(AdminFareDataDraftService drafts, String draft, String id) {
        String token = AdminIdentifierList.token(id);
        saved(drafts.upsertRouteDescription(draft, "", id, "op", "Via", false, "5", NOW));
        saved(drafts.upsertRouteCandidate(draft, "", id, "A", "B", id, "ALTERNATIVE", "Via",
                "1-3", "1,2,3", "1", "3", id, token, id, "A, B, " + token, "MANUAL", id, "OSI", NOW));
        var route = drafts.draftRouteCandidate(draft, id).orElseThrow();
        assertEquals(id, route.candidateId());
        assertEquals(id, route.routeId());
        assertEquals(id, route.pathSignature());
        assertEquals(id, route.fareScaleId());
        var group = drafts.draftRouteEvidenceGroups(draft, id).get(0);
        assertEquals(id, group.requirements().get(0).stationId());
        saved(drafts.createRouteEvidenceGroup(draft, id, id, id, true, false, false, false, NOW));
        var added = drafts.draftRouteEvidenceGroups(draft, id).get(1);
        assertEquals(id, added.groupId());
        assertEquals(id, added.requirements().get(0).stationId());
        var price = saved(drafts.upsertRoutePricing(draft, "", id, id, "PEAK",
                "FARE_TABLE_REFERENCE", id, "1,2", "", "Table", NOW));
        var pricing = drafts.draftRoutePricing(draft, price.rowKey()).orElseThrow();
        assertEquals(id, pricing.candidateId());
        assertEquals(id, pricing.discount());
        assertEquals(id, pricing.fareScaleId());
    }

    private static void caps(AdminFareDataDraftService drafts, String draft, String id) {
        String token = AdminIdentifierList.token(id);
        saved(drafts.upsertCapRule(draft, id, "RAILWAY_DAY", true, id, "", "", "RAIL:CAP_HAS_ZONES",
                "ANY", "04:30", "04:30_NEXT_DAY", "ANY", token, token, "Test", NOW));
        assertTrue(drafts.draftCapRules(draft).stream()
                .anyMatch(rule -> id.equals(rule.identityId()) && id.equals(rule.ruleId())));
        var level = saved(drafts.upsertCapLevel(draft, "", id, "1,2", id, "300", NOW));
        var reopened = drafts.draftCapLevel(draft, level.rowKey()).orElseThrow();
        assertEquals(id, reopened.capIdentityId());
        assertEquals(id, reopened.discount());
    }
}
