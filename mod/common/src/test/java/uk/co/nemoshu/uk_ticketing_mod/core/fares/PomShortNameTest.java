package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;
import uk.co.nemoshu.uk_ticketing_mod.testing.FareDataFixtures;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

final class PomShortNameTest {
    @Test
    void supportsLegacyGapsAndFifteenCharacterConfiguredNames() {
        assertEquals("", new Station(new StationId("A"), "Full name", ZoneSet.fromNumbers(1)).pomShortName());
        assertEquals("ABCDEFGHIJKLMNO", station("ABCDEFGHIJKLMNO").pomShortName());
        String supplementary = new String(Character.toChars(0x1F680)).repeat(15);
        assertEquals(supplementary, station(supplementary).pomShortName());
        assertThrows(IllegalArgumentException.class, () -> station("ABCDEFGHIJKLMNOP"));
        assertThrows(IllegalArgumentException.class, () -> station("A\nB"));
        assertThrows(IllegalArgumentException.class, () -> station("A\n"));
    }

    @Test
    void fareDataCodecRoundTripsExactShortNamesAlongsideUnchangedFullNames() {
        var json = JsonParser.parseString(FareDataFixtures.BASE_SNAPSHOT).getAsJsonObject();
        var original = json.getAsJsonArray("stations").get(0).getAsJsonObject();
        original.addProperty("pomShortName", "A & B LU");
        var codec = new FareDataJsonCodec();
        var decoded = codec.decode(json);
        assertEquals("A & B LU", decoded.stations().get(0).pomShortName());
        assertEquals(original.get("name").getAsString(), decoded.stations().get(0).name());
        var encoded = codec.encode(decoded).getAsJsonArray("stations").get(0).getAsJsonObject();
        assertEquals("A & B LU", encoded.get("pomShortName").getAsString());
        assertEquals(original.get("name"), encoded.get("name"));
    }

    @Test
    void malformedOrOverlongImportedNamesAreRejectedRatherThanCoercedOrTruncated() {
        var json = JsonParser.parseString(FareDataFixtures.BASE_SNAPSHOT).getAsJsonObject();
        var station = json.getAsJsonArray("stations").get(0).getAsJsonObject();
        var codec = new FareDataJsonCodec();
        station.addProperty("pomShortName", "ABCDEFGHIJKLMNOP");
        assertThrows(SnapshotValidationException.class, () -> codec.decode(json));
        station.addProperty("pomShortName", 123);
        assertThrows(SnapshotValidationException.class, () -> codec.decode(json));
        station.addProperty("pomShortName", true);
        assertThrows(SnapshotValidationException.class, () -> codec.decode(json));
    }

    private static Station station(String name) {
        return new Station(new StationId("A"), "Unchanged full name", ZoneSet.fromNumbers(1), name);
    }
}
