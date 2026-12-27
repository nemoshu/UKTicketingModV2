package uk.co.nemoshu.uk_ticketing_mod.web;

import org.junit.jupiter.api.Test;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminCardHistory;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceClass;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.DefaultTicketValidationFirmware;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.PresentedTicketingMedium;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.ValidationInteraction;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.DefaultOysterCore;
import uk.co.nemoshu.uk_ticketing_mod.testing.FirmwareFixtures;
import uk.co.nemoshu.uk_ticketing_mod.web.customer.BackOfficeHistoryPeriod;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AdminRefusalRenderingTest {
    @Test
    void acceptedTapsAndUnrecordedRepeatsLeaveTheSectionEmpty() {
        var now = FirmwareFixtures.TEN_AM;
        var period = new BackOfficeHistoryPeriod("test", "Test", now, now.plusSeconds(5));
        for (var device : List.of(FirmwareFixtures.bus("bus", "journey"),
                FirmwareFixtures.device(DeviceClass.TRAM_READER, "tram", "TRAM-P"))) {
            var store = new FirmwareFixtures.InMemoryFirmwareStore();
            store.putCard(FirmwareFixtures.card(FirmwareFixtures.CARD_1, 2500));
            var firmware = new DefaultTicketValidationFirmware(store, store, store, store, store,
                    new DefaultOysterCore(), FirmwareFixtures.fareFinder());
            var media = List.of(PresentedTicketingMedium.oyster(FirmwareFixtures.CARD_1));
            assertTrue(firmware.processInteraction(new ValidationInteraction(media, device, now)).accepted());
            assertEquals(21, firmware.processInteraction(new ValidationInteraction(media, device, now.plusSeconds(1))).resultCode());
            assertEquals(1, store.tapRecords().size());
            assertTrue(store.tapRecords().get(0).refusal().isEmpty());
            assertEquals("", WebTicketingServlet.refusalSection(AdminCardHistory.refusalsIn(store.tapRecords(), period)));
        }
    }

    @Test
    void refusalSectionShowsLondonTimeAndEscapesTheDevice() {
        var row = new AdminCardHistory.Refusal(Instant.parse("2026-06-17T23:17:13Z"),
                "West <gate> & lane 2", 1210, "Repeated entry");
        String html = WebTicketingServlet.refusalSection(List.of(row));
        assertTrue(html.contains("18/06/2026 00:17:13 BST"), html);
        assertTrue(html.contains("West &lt;gate&gt; &amp; lane 2"));
        assertTrue(html.contains("Code 1210 — Repeated entry"));
        assertFalse(html.contains("<gate>"));
        assertEquals("", WebTicketingServlet.refusalSection(List.of()));
    }
}
