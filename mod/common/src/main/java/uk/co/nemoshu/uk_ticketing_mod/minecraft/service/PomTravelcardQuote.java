package uk.co.nemoshu.uk_ticketing_mod.minecraft.service;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TravelcardEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TravelcardProductConfiguration;

import java.time.LocalDate;

public record PomTravelcardQuote(CardNumber cardNumber, TravelcardProductConfiguration product,
                                 TravelcardEntitlement entitlement) {
    public PomTravelcardQuote {
        if (cardNumber == null || product == null || entitlement == null || !product.available()) {
            throw new IllegalArgumentException("invalid Travelcard quote");
        }
    }

    public boolean matches(CardNumber presentedCard, TravelcardProductConfiguration currentProduct,
                           LocalDate currentLondonDate) {
        return cardNumber.equals(presentedCard)
                && product.equals(currentProduct)
                && currentProduct.available()
                && entitlement.equals(currentProduct.entitlementStarting(currentLondonDate));
    }

    public PomSnapshot.PaymentPreview preview() {
        return new PomSnapshot.PaymentPreview(product.id(), product.displayName(), product.fare().pence(),
                product.zoneCoverage().numbers(), entitlement.validFrom(), entitlement.validUntil());
    }
}
