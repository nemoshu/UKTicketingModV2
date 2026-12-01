package uk.co.nemoshu.uk_ticketing_mod.core.history;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceClass;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TransportMode;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.FirmwareTapRecord;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.FirmwareTapRecordSource;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.BalanceMovement;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.JourneyFareAssessment;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OutcomeCategory;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterTapAction;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonTapRecordRepository;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class HistoryTapComponentsTest {
    @TempDir
    Path directory;

    @Test
    void bothComponentsUseTheVirtualFarewiseTramStopIdentity() {
        Instant at = Instant.parse("2026-06-17T09:00:00Z");
        StationId stopId = new StationId("TRAM-CYE");
        StationId farewiseStation = stopId;
        JourneyFareAssessment railAssessment = JourneyFareAssessment.settled(
                TransportMode.RAIL, "journey-1", at.minusSeconds(600), at,
                Money.ofPence(220), Money.ZERO, Money.ofPence(220), false,
                Optional.of(farewiseStation));
        FirmwareTapRecord composite = new FirmwareTapRecord(
                Optional.of(new CardNumber("card-1")), new DeviceId("tram-reader"), DeviceClass.TRAM_READER,
                at, 0, OutcomeCategory.ACCEPTED,
                Optional.of(OysterTapAction.GATELINE_RAIL_TOUCH_OUT_AND_TRAM_TOUCH),
                Optional.of(stopId), Optional.empty(),
                List.of(new BalanceMovement(Money.ofPence(475), "RAIL_FARE_ADJUSTMENT"),
                        new BalanceMovement(Money.ofPence(-175), "TRAM_FARE")),
                Optional.of(Money.ofPence(605)), Optional.empty(), FirmwareTapRecordSource.DELEGATED,
                Optional.of("journey-1"), List.of(), Optional.empty(), List.of(railAssessment));

        List<FirmwareTapRecord> parts = HistoryTapComponents.split(composite);

        assertEquals(2, parts.size());
        assertEquals(Optional.of(farewiseStation), parts.get(0).stationId());
        assertEquals(Optional.of(stopId), parts.get(1).stationId());
    }

    @Test
    void persistedFareAssessmentsRetainTheStationAndOlderRecordsStillLoad() throws Exception {
        JsonTapRecordRepository repository = new JsonTapRecordRepository(directory);
        Instant at = Instant.parse("2026-06-17T09:00:00Z");
        StationId farewiseStation = new StationId("TRAM-CYE");
        JourneyFareAssessment assessment = JourneyFareAssessment.settled(
                TransportMode.RAIL, "journey-1", at.minusSeconds(600), at,
                Money.ofPence(220), Money.ZERO, Money.ofPence(220), false,
                Optional.of(farewiseStation));
        CardNumber card = new CardNumber("card-1");
        repository.append(new FirmwareTapRecord(
                Optional.of(card), new DeviceId("tram-reader"), DeviceClass.TRAM_READER,
                at, 0, OutcomeCategory.ACCEPTED,
                Optional.of(OysterTapAction.GATELINE_RAIL_TOUCH_OUT_AND_TRAM_TOUCH),
                Optional.of(new StationId("TRAM-CYE")), Optional.empty(), List.of(),
                Optional.of(Money.ofPence(605)), Optional.empty(), FirmwareTapRecordSource.DELEGATED,
                Optional.of("journey-1"), List.of(), Optional.empty(), List.of(assessment)));

        assertEquals(Optional.of(farewiseStation), repository.recentFor(card, 1).get(0)
                .fareAssessments().get(0).settledAtStation());

        Path file;
        try (var files = Files.list(directory)) {
            file = files.findFirst().orElseThrow();
        }
        var legacy = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        legacy.getAsJsonArray("fareAssessments").get(0).getAsJsonObject().remove("settledAtStation");
        Files.writeString(file, legacy + System.lineSeparator());

        assertEquals(Optional.empty(), repository.recentFor(card, 1).get(0)
                .fareAssessments().get(0).settledAtStation());
    }
}
