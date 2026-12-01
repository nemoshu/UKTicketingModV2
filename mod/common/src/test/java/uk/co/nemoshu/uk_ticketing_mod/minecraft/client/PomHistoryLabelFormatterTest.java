package uk.co.nemoshu.uk_ticketing_mod.minecraft.client;

import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.PomHistoryRow;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class PomHistoryLabelFormatterTest {
    @Test
    void wrapsJourneysWithoutChangingEitherConfiguredName() {
        assertEquals(List.of("Gravel Mine LU\nto Brookside LU", "ABCDEFGHIJKLMNO\nto PQRSTUVWXYZABCD"),
                format("Gravel Mine LU to Brookside LU", "ABCDEFGHIJKLMNO to PQRSTUVWXYZABCD"));
    }

    @Test
    void preservesDistinctConfiguredNamesInsteadOfGeneratingAbbreviations() {
        assertEquals(List.of("Brookside NR", "Brookside LU", "Middle-name A", "Middle-name B"),
                format("Brookside NR", "Brookside LU", "Middle-name A", "Middle-name B"));
    }

    @Test
    void retainsMissingTouchTextAndUsesTwoLinesForConfiguredBusRoutes() {
        assertEquals(List.of("Origin\nto [No touch-out]", "[No touch-in]\nto Destination",
                        "Pay as you go", "Bus journey,\nroute N19"),
                format("Origin to [No touch-out]", "[No touch-in] to Destination", "Pay as you go", "Bus journey, route N19"));
    }

    @Test
    void toleratesAbsentRowsAndDoesNotTruncateLegacyLabels() {
        assertEquals(List.of(), PomHistoryLabelFormatter.format(null));
        String legacy = "A long legacy label with important distinguishing words";
        assertEquals(List.of(legacy), format(legacy));
    }

    private static List<String> format(String... actions) {
        return PomHistoryLabelFormatter.format(java.util.Arrays.stream(actions)
                .map(action -> new PomHistoryRow("", "", action, "", "")).toList());
    }
}
