package uk.co.nemoshu.uk_ticketing_mod.web;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.FulInstructionId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TravelcardEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstruction;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstructionFailure;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstructionFailureReason;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstructionType;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TravelcardProductConfiguration;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class WebTicketingServletPassengerZonesTest {
    private static final TravelcardEntitlement TRAVELCARD = new TravelcardEntitlement(
            ZoneSet.fromNumbers(1, 2), LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 7));
    private static final FulInstruction INSTRUCTION = new FulInstruction(new FulInstructionId("rb-1"),
            new CardNumber("1234567890"), FulInstructionType.TRAVELCARD_LOAD,
            Optional.empty(), Optional.of(TRAVELCARD), Instant.parse("2026-11-01T10:00:00Z"));

    @Test
    void summaryAndPendingAndFailedRowsUseTheSamePassengerRange() throws Exception {
        assertPassengerRange(fragment("travelcardsFragment", new Class<?>[]{List.class}, List.of(TRAVELCARD)));
        String pending = fragment("pendingFulFragment", new Class<?>[]{List.class, boolean.class},
                List.of(INSTRUCTION), false);
        assertPassengerRange(pending);
        assertTrue(pending.contains("Zones 1-2 01/11/2026 to 07/11/2026"));
        FulInstructionFailure failure = new FulInstructionFailure(INSTRUCTION,
                Instant.parse("2026-11-01T10:01:00Z"), FulInstructionFailureReason.TRAVELCARD_COVERAGE_NOT_CONTIGUOUS);
        String failed = fragment("failedFulFragment", new Class<?>[]{List.class, boolean.class},
                List.of(failure), false);
        assertPassengerRange(failed);
        assertTrue(failed.contains("Travelcard zones would not be contiguous with products already on the card."));
    }

    @Test
    void onlyAdministratorsCanMatchIdenticalFailedLoadsToTheirOriginalReferences() throws Exception {
        var other = new FulInstruction(new FulInstructionId("rb-2<&>"), INSTRUCTION.cardNumber(),
                INSTRUCTION.type(), Optional.empty(), Optional.of(TRAVELCARD), INSTRUCTION.issuedAt());
        var time = Instant.parse("2026-11-01T10:01:00Z");
        var reason = FulInstructionFailureReason.TRAVELCARD_COVERAGE_NOT_CONTIGUOUS;
        var pending = List.of(INSTRUCTION, other);
        var failed = List.of(new FulInstructionFailure(other, time, reason),
                new FulInstructionFailure(INSTRUCTION, time, reason));
        Class<?>[] types = {List.class, boolean.class};
        String first = "rb-1";
        String second = "rb-2&lt;&amp;&gt;";
        String issued = fragment("pendingFulFragment", types, pending, true);
        String rejected = fragment("failedFulFragment", types, failed, true);
        assertTrue(issued.contains(first) && issued.contains(second));
        assertTrue(rejected.contains(first) && rejected.contains(second));
        assertTrue(issued.indexOf(first) < issued.indexOf(second));
        assertTrue(rejected.indexOf(second) < rejected.indexOf(first));
        assertFalse(issued.contains("rb-2<") || rejected.contains("rb-2<"));

        String customer = fragment("pendingFulFragment", types, pending, false)
                + fragment("failedFulFragment", types, failed, false);
        assertFalse(customer.contains("rb-"));
        assertFalse(customer.contains("Reference"));
    }

    @Test
    void selectorAndPublicPricesUsePassengerRangesWithoutChangingProductValues() throws Exception {
        var product = new TravelcardProductConfiguration("weekly-12", "Weekly <Travelcard>",
                TRAVELCARD.zoneCoverage(), Money.ofPence(4500), 7, true);
        String selector = fragment("customerTravelcardProductOptionsFragment",
                new Class<?>[]{List.class, String.class}, List.of(product), product.id());
        assertPassengerRange(selector);
        assertTrue(selector.contains("value=\"weekly-12\" selected"));
        assertTrue(selector.contains("Weekly &lt;Travelcard&gt; - Zones 1-2, 7 days, \u00a345.00"));
        String prices = fragment("publicTravelcardProductsFragment", new Class<?>[]{List.class}, List.of(product));
        assertPassengerRange(prices);
        assertTrue(prices.contains("Weekly &lt;Travelcard&gt;"));
        assertTrue(prices.contains("\u00a345.00"));
        assertTrue(prices.contains("7 days"));
    }

    @Test
    void monetaryInstructionsStillShowTheirAmount() throws Exception {
        FulInstruction topUp = new FulInstruction(new FulInstructionId("top-up"), INSTRUCTION.cardNumber(),
                FulInstructionType.TOP_UP, Optional.of(Money.ofPence(1000)), Optional.empty(), INSTRUCTION.issuedAt());
        String pending = fragment("pendingFulFragment", new Class<?>[]{List.class, boolean.class}, List.of(topUp), false);
        assertTrue(pending.contains("\u00a310.00"));
        assertFalse(pending.contains("Zones"));
    }

    private static void assertPassengerRange(String html) {
        assertTrue(html.contains("Zones 1-2"));
        assertFalse(html.contains("[1, 2]"));
    }

    private static String fragment(String name, Class<?>[] types, Object... arguments) throws Exception {
        Method method = WebTicketingServlet.class.getDeclaredMethod(name, types);
        method.setAccessible(true);
        return (String) method.invoke(null, arguments);
    }
}
