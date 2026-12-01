package uk.co.nemoshu.uk_ticketing_mod.core.firmware;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterCardState;

import java.util.Optional;

public interface OysterCardRepository {
    Optional<OysterCardState> find(CardNumber cardNumber);

    void save(OysterCardState cardState);
}
