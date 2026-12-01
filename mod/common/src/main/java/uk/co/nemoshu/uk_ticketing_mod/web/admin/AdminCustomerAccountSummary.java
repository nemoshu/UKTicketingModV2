package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.WebCustomerAccount;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public record AdminCustomerAccountSummary(
        UUID customerId,
        String username,
        List<CardNumber> associatedCards,
        boolean disabled,
        Instant createdAt
) {
    public AdminCustomerAccountSummary {
        if (customerId == null || username == null || username.isBlank() || createdAt == null) {
            throw new IllegalArgumentException("customer account summary fields must not be null or blank");
        }
        associatedCards = associatedCards == null ? List.of() : List.copyOf(associatedCards);
    }

    public static AdminCustomerAccountSummary from(WebCustomerAccount account) {
        return new AdminCustomerAccountSummary(
                account.customerId(),
                account.username(),
                account.associatedCards().stream()
                        .sorted(Comparator.comparing(CardNumber::value))
                        .toList(),
                account.disabled(),
                account.createdAt()
        );
    }
}
