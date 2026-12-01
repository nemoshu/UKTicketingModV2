package uk.co.nemoshu.uk_ticketing_mod.web.auth;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

public record WebCustomerAccount(
        UUID customerId,
        String username,
        PasswordCredential credential,
        Set<CardNumber> associatedCards,
        boolean disabled,
        Instant createdAt
) {
    public WebCustomerAccount {
        if (customerId == null || username == null || username.isBlank() || credential == null || createdAt == null) {
            throw new IllegalArgumentException("customer account required fields must not be null or blank");
        }
        associatedCards = associatedCards == null ? Set.of() : Set.copyOf(associatedCards);
    }
}
