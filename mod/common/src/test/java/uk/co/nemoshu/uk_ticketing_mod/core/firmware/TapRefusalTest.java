package uk.co.nemoshu.uk_ticketing_mod.core.firmware;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceClass;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.DefaultFareFinderCore;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.DefaultOysterCore;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterCore;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonTapRecordRepository;
import uk.co.nemoshu.uk_ticketing_mod.testing.FirmwareFixtures;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static uk.co.nemoshu.uk_ticketing_mod.testing.FirmwareFixtures.*;

final class TapRefusalTest {
    @TempDir Path directory;

    private final DeviceConfiguration entry = device(DeviceClass.ENTRY_BARRIER, "gate", "CRS");

    private void exercise(DeviceConfiguration device, OysterCore core, TapRefusal.Cause cause) throws IOException {
        var store = new FirmwareFixtures.InMemoryFirmwareStore();
        var initial = card(CARD_1, 1000);
        store.putCard(initial);
        var firmware = new DefaultTicketValidationFirmware(store, store, store, store, store, core,
                new DefaultFareFinderCore(directory.resolve("fares")));
        var result = firmware.processInteraction(new ValidationInteraction(
                List.of(PresentedTicketingMedium.oyster(CARD_1)), device, TEN_AM));
        assertEquals(new ValidationResult(75, Optional.of("Seek assistance 75")), result);
        assertEquals(Optional.of(initial), store.find(CARD_1));
        assertEquals(1, store.tapRecords().size());
        var record = store.tapRecords().get(0);
        assertEquals(new TapRefusal(cause, device.displayLabel()), record.refusal().orElseThrow());
        var path = directory.resolve("taps");
        new JsonTapRecordRepository(path).append(record);
        assertEquals(List.of(record), new JsonTapRecordRepository(path).historyFor(CARD_1));
        assertFalse(Files.readString(path.resolve("2026-06-17.jsonl")).contains("sensitive"));
    }

    @Test
    void unsupportedDeviceKeepsTheLabelAtTheTap() throws IOException {
        var off = oysterDisabledDevice(DeviceClass.ENTRY_BARRIER, "gate", "CRS");
        var named = new DeviceConfiguration(off.deviceId(), off.deviceClass(), off.stationId(),
                off.acceptedMediumClasses(), off.busJourneyContext(), "West gate");
        exercise(named, q -> { throw new AssertionError("unexpected delegation"); }, TapRefusal.Cause.UNSUPPORTED_CARD);
    }

    @Test
    void noApplicableDataIsSeparateFromInvalidData() throws IOException {
        Files.createDirectory(directory.resolve("fares"));
        exercise(entry, new DefaultOysterCore(), TapRefusal.Cause.NO_APPLICABLE_FARE_DATA);
    }

    @Test
    void malformedIndexRequiresRepair() throws IOException {
        Files.writeString(Files.createDirectory(directory.resolve("fares")).resolve("index.json"), "{}");
        exercise(entry, new DefaultOysterCore(), TapRefusal.Cause.INVALID_FARE_DATA);
    }

    @Test
    void missingListedFileRequiresRepair() throws IOException {
        Files.writeString(Files.createDirectory(directory.resolve("fares")).resolve("index.json"), """
                {"schemaVersion":1,"snapshots":[{"file":"sensitive.json"}]}
                """);
        exercise(entry, new DefaultOysterCore(), TapRefusal.Cause.INVALID_FARE_DATA);
    }

    @Test
    void otherFailuresAreNotMisreportedAsFareDataProblems() throws IOException {
        exercise(entry, q -> { throw new IllegalStateException("sensitive"); }, TapRefusal.Cause.PROCESSING_FAILURE);
    }
}
