package uk.co.nemoshu.uk_ticketing_mod.minecraft.service;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ConcessionEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.HopperState;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterCardState;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TravelcardProductConfiguration;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class PomTravelcardQuoteTest {
    private static final CardNumber CARD = new CardNumber("1234567890");
    private static final LocalDate DATE = LocalDate.of(2026, 10, 19);
    private static final TravelcardProductConfiguration PRODUCT = new TravelcardProductConfiguration(
            "weekly-12", "Weekly Travelcard", ZoneSet.fromNumbers(1, 2), Money.ofPence(4270), 7, true);

    @Test
    void previewCarriesStructuredPriceAndValidity() {
        var quote = new PomTravelcardQuote(CARD, PRODUCT, PRODUCT.entitlementStarting(DATE));

        assertEquals(4270, quote.preview().pricePence());
        assertEquals("£42.70", PomMoneyFormatter.pounds(Money.ofPence(quote.preview().pricePence())));
        assertEquals("Weekly Travelcard", quote.preview().label());
        assertEquals(DATE, quote.preview().validFrom());
        assertEquals(DATE.plusDays(6), quote.preview().validUntil());
        assertTrue(quote.matches(CARD, PRODUCT, DATE));
    }

    @Test
    void cardProductAndDateChangesInvalidateTheQuote() {
        var quote = new PomTravelcardQuote(CARD, PRODUCT, PRODUCT.entitlementStarting(DATE));

        assertFalse(quote.matches(new CardNumber("9999999999"), PRODUCT, DATE));
        assertFalse(quote.matches(CARD, new TravelcardProductConfiguration("weekly-12", "Weekly Travelcard",
                ZoneSet.fromNumbers(1, 2), Money.ofPence(4300), 7, true), DATE));
        assertFalse(quote.matches(CARD, new TravelcardProductConfiguration("weekly-12", "Weekly Travelcard",
                ZoneSet.fromNumbers(1, 2), Money.ofPence(4270), 7, false), DATE));
        assertFalse(quote.matches(CARD, PRODUCT, DATE.plusDays(1)));
    }

    @Test
    void applyingQuotedEntitlementLeavesPaygBalanceUnchanged() {
        var quote = new PomTravelcardQuote(CARD, PRODUCT, PRODUCT.entitlementStarting(DATE));
        OysterCardState before = new OysterCardState(CARD, UUID.randomUUID(), Money.ofPence(5000),
                false, ConcessionEntitlement.ADULT, List.of(), Optional.empty(), List.of(),
                HopperState.EMPTY, Set.of(), Optional.empty());

        OysterCardState after = MinecraftPomService.withTravelcard(before, quote.entitlement());

        assertEquals(Money.ofPence(5000), after.balance());
        assertEquals(List.of(quote.entitlement()), after.travelcards());
        assertTrue(before.travelcards().isEmpty());
    }
}
