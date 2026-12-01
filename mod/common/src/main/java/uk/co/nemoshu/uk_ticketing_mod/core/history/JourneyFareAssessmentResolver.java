package uk.co.nemoshu.uk_ticketing_mod.core.history;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TransportMode;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.FirmwareTapRecord;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.JourneyFareAssessment;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OutcomeCategory;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterTapAction;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Resolves complete tap history before either display applies its row/window limit. */
public final class JourneyFareAssessmentResolver {
    private final Map<JourneyKey, Attribution> attributions;

    public JourneyFareAssessmentResolver(List<FirmwareTapRecord> records) {
        List<FirmwareTapRecord> chronological = records.stream()
                .sorted(Comparator.comparing(FirmwareTapRecord::interactionTime)).toList();
        Set<TransactionComponent> reversed = new HashSet<>();
        for (FirmwareTapRecord record : chronological) {
            record.reversalDetails().forEach(reversal -> {
                TransportMode component = switch (reversal.reversalAction()) {
                    case PRIOR_RAIL_ENTRY_REVERSED -> TransportMode.RAIL;
                    case PRIOR_TRAM_TAP_REVERSED -> TransportMode.TRAM;
                    default -> null;
                };
                if (component != null) {
                    reversal.reversedTransactionId().ifPresent(id ->
                            reversed.add(new TransactionComponent(record.cardNumber(), id, component)));
                }
            });
        }

        Set<TransactionComponent> seen = new HashSet<>();
        Map<JourneyKey, List<JourneyFareAssessment>> assessments = new HashMap<>();
        Set<JourneyKey> unsettled = new HashSet<>();
        for (FirmwareTapRecord record : chronological) {
            if (record.outcomeCategory() == OutcomeCategory.ACCEPTED
                    && record.oysterTapAction().filter(action -> action == OysterTapAction.TOUCH_IN
                    || action == OysterTapAction.OSI_REENTRY).isPresent()) {
                keyFor(record, TransportMode.RAIL).ifPresent(unsettled::add);
            }
            for (JourneyFareAssessment assessment : record.fareAssessments()) {
                Optional<TransactionComponent> transaction = record.transactionId().map(id ->
                        new TransactionComponent(record.cardNumber(), id, assessment.component()));
                if (transaction.filter(id -> reversed.contains(id) || !seen.add(id)).isPresent()) {
                    continue;
                }
                JourneyKey key = new JourneyKey(record.cardNumber(), assessment.component(), assessment.journeyChainId());
                assessments.computeIfAbsent(key, ignored -> new ArrayList<>()).add(assessment);
                unsettled.remove(key);
            }
        }
        Map<JourneyKey, Attribution> resolved = new HashMap<>();
        assessments.forEach((key, values) -> {
            Money outsideCharge = Money.ZERO;
            for (JourneyFareAssessment assessment : values) {
                outsideCharge = outsideCharge.plus(assessment.outsideTravelcardCharge());
            }
            resolved.put(key, new Attribution(Optional.of(values.get(values.size() - 1)),
                    outsideCharge, unsettled.contains(key)));
        });
        attributions = Map.copyOf(resolved);
    }

    public Attribution forRecord(FirmwareTapRecord record, TransportMode component) {
        return keyFor(record, component).map(key -> attributions.getOrDefault(key, Attribution.NONE))
                .orElse(Attribution.NONE);
    }

    private static Optional<JourneyKey> keyFor(FirmwareTapRecord record, TransportMode component) {
        Optional<String> id = record.fareAssessments().stream()
                .filter(assessment -> assessment.component() == component)
                .map(JourneyFareAssessment::journeyChainId).findFirst();
        if (id.isEmpty() && component == TransportMode.RAIL) {
            id = record.journeyChainId();
        }
        return id.map(value -> new JourneyKey(record.cardNumber(), component, value));
    }

    public record Attribution(Optional<JourneyFareAssessment> latest, Money outsideTravelcardCharge, boolean unsettled) {
        public static final Attribution NONE = new Attribution(Optional.empty(), Money.ZERO, false);

        public boolean capReducedCharge() {
            return !unsettled && latest.filter(JourneyFareAssessment::capReducedCharge).isPresent();
        }

        public boolean travelcardExtensionCharged() {
            return outsideTravelcardCharge.compareTo(Money.ZERO) > 0;
        }
    }

    private record JourneyKey(Optional<CardNumber> cardNumber, TransportMode component, String id) {
    }

    private record TransactionComponent(Optional<CardNumber> cardNumber, UUID id, TransportMode component) {
    }
}
