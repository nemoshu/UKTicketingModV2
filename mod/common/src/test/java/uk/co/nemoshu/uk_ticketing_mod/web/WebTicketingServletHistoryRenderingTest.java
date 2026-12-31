package uk.co.nemoshu.uk_ticketing_mod.web;

import uk.co.nemoshu.uk_ticketing_mod.web.customer.BackOfficeHistoryDetail;
import uk.co.nemoshu.uk_ticketing_mod.web.customer.BackOfficeHistoryItem;
import uk.co.nemoshu.uk_ticketing_mod.web.customer.BackOfficeHistoryView;
import uk.co.nemoshu.uk_ticketing_mod.web.customer.BackOfficeHistoryPeriod;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Map;
import uk.co.nemoshu.uk_ticketing_mod.web.template.HtmlTemplateRenderer;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class WebTicketingServletHistoryRenderingTest {
    @Test
    void rendersFramedRailJourneyWithOneOrderedRowPerProjectedInteraction() throws Exception {
        BackOfficeHistoryItem rail = new BackOfficeHistoryItem(
                "frame-1",
                Instant.parse("2026-06-17T09:10:00Z"),
                LocalDate.parse("2026-06-17"),
                "Wednesday, 17 June 2026",
                "10:00 - 10:10",
                "A to B",
                "£4.20",
                "£45.80",
                List.of(
                        new BackOfficeHistoryDetail("10:10", "Touch out, B", "£1.20", "£45.80"),
                        new BackOfficeHistoryDetail("10:04", "Touched pink card reader, P", "", "£47.00"),
                        new BackOfficeHistoryDetail("10:00", "Touch in, A", "£3.00", "£47.00")
                )
        );

        String html = render(List.of(rail));

        assertTrue(html.contains("<table class=\"history-table\">"));
        assertTrue(html.contains("<tr class=\"history-frame\" data-frame=\"history-frame-0\">"));
        assertTrue(html.contains("class=\"history-summary-control\" type=\"button\" aria-expanded=\"false\" aria-controls=\"history-frame-0-detail-0 history-frame-0-detail-1 history-frame-0-detail-2\">A to B</button>"));
        assertTrue(html.contains("<tr class=\"history-detail\" id=\"history-frame-0-detail-0\" hidden>"));
        assertTrue(html.contains("<tr class=\"history-detail\" id=\"history-frame-0-detail-1\" hidden>"));
        assertTrue(html.contains("<tr class=\"history-detail\" id=\"history-frame-0-detail-2\" hidden>"));
        assertTrue(html.indexOf("Touch out, B") < html.indexOf("Touched pink card reader, P"));
        assertTrue(html.indexOf("Touched pink card reader, P") < html.indexOf("Touch in, A"));
        assertTrue(html.contains("<td>£3.00</td><td>£47.00</td>"));
        assertTrue(html.contains("<td>£1.20</td><td>£45.80</td>"));
        assertTrue(html.contains("<td colspan=\"2\">Wednesday, 17 June 2026</td>"));
        assertTrue(html.contains("<th>Date / Time</th><th>Journey / Action</th>"));
        assertFalse(html.contains("<details"));
        assertFalse(html.contains("<th>Result</th>"));
        assertFalse(html.contains("Show charging details"));
        assertFalse(html.contains("tabindex=\"0\""));
    }

    @Test
    void leavesBusJourneyAsAnOrdinaryUnframedRow() throws Exception {
        BackOfficeHistoryItem bus = new BackOfficeHistoryItem(
                "bus-1",
                Instant.parse("2026-06-17T09:10:00Z"),
                LocalDate.parse("2026-06-17"),
                "Wed 17 Jun 2026",
                "10:10",
                "Route 73, King's Cross",
                "£1.75",
                "£45.80",
                List.of()
        );

        String html = render(List.of(bus));

        assertTrue(html.contains("<td class=\"history-action\">Route 73, King&#x27;s Cross</td><td>£1.75</td><td>£45.80</td>"));
        assertFalse(html.contains("history-frame"));
        assertFalse(html.contains("history-summary-control"));
        assertFalse(html.contains("history-detail"));
        assertFalse(html.contains("aria-controls"));
    }

    @Test
    void rendersDailyTotalAndBothIndicatorsWithoutScriptOrHover() throws Exception {
        Instant time = Instant.parse("2026-06-17T09:10:00Z");
        BackOfficeHistoryItem journey = new BackOfficeHistoryItem("journey", time,
                LocalDate.parse("2026-06-17"), "Wed 17 Jun 2026", "10:10", "A < B", "£0.90", "£9.10",
                List.of(), Optional.of(Money.ofPence(90)), true, true, List.of(time));
        String html = render(List.of(journey));
        assertTrue(html.contains("<td class=\"history-daily-total\"><strong>£0.90</strong> daily total</td>"));
        assertTrue(html.contains("class=\"history-capped\""));
        assertTrue(html.contains("A &lt; B"));
        assertTrue(html.contains("</td><td><span class=\"history-charge-capped\"><span class=\"history-cap-indicator\"><svg"));
        assertTrue(html.contains("<circle cx=\"8\" cy=\"8\" r=\"8\" fill=\"#208a3d\""));
        assertTrue(html.contains("d=\"M8 12V4m-3 3 3-3 3 3\""));
        assertTrue(html.contains("width=\"16\" height=\"16\" aria-hidden=\"true\" focusable=\"false\""));
        assertTrue(html.contains("<span class=\"visually-hidden\">Capped: A cap reduced this journey charge</span>"));
        assertTrue(html.contains("</span>£0.90</span></td><td>£9.10</td>"));
        assertFalse(html.contains(">Capped<span"));
        assertTrue(html.contains("Travelcard extension<span class=\"visually-hidden\">: Charged for travel outside your Travelcard zones"));
        assertFalse(html.contains("title="));
    }

    @Test
    void leavesUncappedAndTravelcardOnlyChargesWithoutACapIcon() throws Exception {
        Instant time = Instant.parse("2026-06-17T09:10:00Z");
        var journey = new BackOfficeHistoryItem("extension", time, LocalDate.parse("2026-06-17"),
                "Wed 17 Jun 2026", "10:10", "A to B", "£1.50", "£8.50", List.of(),
                Optional.of(Money.ofPence(150)), false, true, List.of(time));

        String html = render(List.of(journey));
        assertTrue(html.contains("Travelcard extension<span class=\"visually-hidden\">: Charged for travel outside your Travelcard zones"));
        assertTrue(html.contains("</td><td>£1.50</td><td>£8.50</td>"));
        assertFalse(html.contains("history-cap-indicator"));
        assertFalse(html.contains("Capped:"));
    }

    @Test
    void topUpOnlyDayShowsZeroDailyTotal() throws Exception {
        Instant at = Instant.parse("2026-06-17T09:10:00Z");
        var credit = new BackOfficeHistoryItem("credit", at, LocalDate.parse("2026-06-17"),
                "Wednesday, 17 June 2026", "10:10", "Topped up, Alpha Central", "+£10.00", "£50.00", List.of());
        assertTrue(render(List.of(credit)).contains("<strong>£0.00</strong> daily total"));
    }

    @Test
    void writesSyntheticBrowserPreviewUsingTheProductionTemplateAndAssets() throws Exception {
        Instant at = Instant.parse("2026-06-17T09:10:00Z");
        var capped = new BackOfficeHistoryItem("capped", at, LocalDate.parse("2026-06-17"),
                "Wednesday, 17 June 2026", "10:00 - 10:10", "Alpha Central to Beta Square", "£0.90", "£49.10",
                List.of(new BackOfficeHistoryDetail("10:10", "Touch out, Beta Square", "+£6.05", "£49.10"),
                        new BackOfficeHistoryDetail("10:00", "Touch in, Alpha Central", "£6.95", "£43.05")),
                Optional.of(Money.ofPence(90)), true, false, List.of(at.minusSeconds(600), at));
        var incomplete = new BackOfficeHistoryItem("incomplete", at.minusSeconds(3600), LocalDate.parse("2026-06-17"),
                "Wednesday, 17 June 2026", "09:10 - ????", "Gamma Junction to [No touch-out]", "£6.95", "£43.05",
                List.of(new BackOfficeHistoryDetail("09:10", "Touch in, Gamma Junction", "£6.95", "£43.05")),
                Optional.of(Money.ofPence(695)), false, false, List.of(at.minusSeconds(3600)));
        var credit = new BackOfficeHistoryItem("credit", at.minusSeconds(86400), LocalDate.parse("2026-06-16"),
                "Tuesday, 16 June 2026", "10:10", "Topped up, Alpha Central", "+£10.00", "£50.00", List.of());
        String html = new HtmlTemplateRenderer().renderWithTrustedHtml("customer-history.html", Map.of(
                "cardNumber", "synthetic-preview", "cardUrlPart", "synthetic-preview",
                "message", "", "fromDate", "2026-06-10", "untilDate", "2026-06-17",
                "minDate", "2026-04-22", "maxDate", "2026-06-17"), Map.of(
                "periodOptions", "<option value=\"recent\" selected>Last seven days</option><option value=\"custom\">Custom date range</option>",
                "historyRows", render(List.of(capped, incomplete, credit))));
        assertTrue(html.contains("id=\"toggle-details-bottom\""));
        assertTrue(html.contains("Your journey history details are available for a maximum of eight weeks."));
        assertFalse(html.contains("{{"));
        Path preview = Path.of("build/history-match-preview");
        Files.createDirectories(preview.resolve("static"));
        Files.writeString(preview.resolve("index.html"), html.replace("/static/", "./static/"));
        for (String asset : List.of("style.css", "history-details.js", "history-date-range.js")) {
            try (var stream = getClass().getResourceAsStream("/assets/uk-ticketing-mod/web/static/" + asset)) {
                Files.copy(stream, preview.resolve("static").resolve(asset), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }

    private static String render(List<BackOfficeHistoryItem> items) throws Exception {
        BackOfficeHistoryPeriod period = new BackOfficeHistoryPeriod("test", "Test",
                Instant.parse("2026-06-17T03:30:00Z"), Instant.parse("2026-06-18T03:30:00Z"));
        Method method = WebTicketingServlet.class.getDeclaredMethod("historyRowsFragment", BackOfficeHistoryView.class);
        method.setAccessible(true);
        return (String) method.invoke(null, new BackOfficeHistoryView(List.of(period), period, items));
    }
}
