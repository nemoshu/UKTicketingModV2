package uk.co.nemoshu.uk_ticketing_mod.core.firmware;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;

import java.util.Optional;

public record PresentedTicketingMedium(
        TicketMediumClass mediumClass,
        Optional<CardNumber> cardNumber,
        Optional<PresentationFailure> presentationFailure
) {
    public PresentedTicketingMedium {
        if (mediumClass == null) {
            throw new IllegalArgumentException("ticket medium class must not be null");
        }
        cardNumber = cardNumber == null ? Optional.empty() : cardNumber;
        presentationFailure = presentationFailure == null ? Optional.empty() : presentationFailure;
        if (presentationFailure.isEmpty() && mediumClass == TicketMediumClass.OYSTER && cardNumber.isEmpty()) {
            throw new IllegalArgumentException("readable Oyster medium must carry a card number");
        }
    }

    public static PresentedTicketingMedium oyster(CardNumber cardNumber) {
        return new PresentedTicketingMedium(TicketMediumClass.OYSTER, Optional.of(cardNumber), Optional.empty());
    }

    public static PresentedTicketingMedium failed(TicketMediumClass mediumClass, Optional<CardNumber> cardNumber, PresentationFailure failure) {
        return new PresentedTicketingMedium(mediumClass, cardNumber, Optional.of(failure));
    }
}
