package uk.co.nemoshu.uk_ticketing_mod.core.oyster;

import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TransportMode;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/** Decision-time evidence for history; never an input to charging. */
public record JourneyFareAssessment(
        TransportMode component,
        String journeyChainId,
        Instant journeyStartedAt,
        Instant assessedAt,
        Money uncappedTotalFare,
        Money committedFareBefore,
        Money committedFareAfter,
        boolean capReducedCharge,
        Money outsideTravelcardCharge,
        Optional<StationId> settledAtStation
) {
    public JourneyFareAssessment(
            TransportMode component,
            String journeyChainId,
            Instant journeyStartedAt,
            Instant assessedAt,
            Money uncappedTotalFare,
            Money committedFareBefore,
            Money committedFareAfter,
            boolean capReducedCharge,
            Money outsideTravelcardCharge
    ) {
        this(component, journeyChainId, journeyStartedAt, assessedAt, uncappedTotalFare,
                committedFareBefore, committedFareAfter, capReducedCharge, outsideTravelcardCharge,
                Optional.empty());
    }

    public JourneyFareAssessment {
        Objects.requireNonNull(component, "component");
        Objects.requireNonNull(journeyStartedAt, "journeyStartedAt");
        Objects.requireNonNull(assessedAt, "assessedAt");
        Objects.requireNonNull(uncappedTotalFare, "uncappedTotalFare");
        Objects.requireNonNull(committedFareBefore, "committedFareBefore");
        Objects.requireNonNull(committedFareAfter, "committedFareAfter");
        Objects.requireNonNull(outsideTravelcardCharge, "outsideTravelcardCharge");
        settledAtStation = settledAtStation == null ? Optional.empty() : settledAtStation;
        if (journeyChainId == null || journeyChainId.isBlank()) {
            throw new IllegalArgumentException("fare assessment requires a journey identity");
        }
        if (committedFareBefore.isNegative()
                || committedFareAfter.compareTo(committedFareBefore) < 0
                || uncappedTotalFare.compareTo(committedFareAfter) < 0
                || outsideTravelcardCharge.isNegative()
                || outsideTravelcardCharge.compareTo(committedFareAfter.minus(committedFareBefore)) > 0) {
            throw new IllegalArgumentException("inconsistent fare assessment amounts");
        }
        if (capReducedCharge != (committedFareAfter.compareTo(uncappedTotalFare) < 0)) {
            throw new IllegalArgumentException("cap attribution must match the assessed fare reduction");
        }
    }

    public static JourneyFareAssessment settled(
            TransportMode component,
            String journeyChainId,
            Instant journeyStartedAt,
            Instant assessedAt,
            Money uncappedTotalFare,
            Money committedFareBefore,
            Money committedFareAfter,
            boolean outsideTravelcardCoverage
    ) {
        return settled(component, journeyChainId, journeyStartedAt, assessedAt, uncappedTotalFare,
                committedFareBefore, committedFareAfter, outsideTravelcardCoverage, Optional.empty());
    }

    public static JourneyFareAssessment settled(
            TransportMode component,
            String journeyChainId,
            Instant journeyStartedAt,
            Instant assessedAt,
            Money uncappedTotalFare,
            Money committedFareBefore,
            Money committedFareAfter,
            boolean outsideTravelcardCoverage,
            Optional<StationId> settledAtStation
    ) {
        return new JourneyFareAssessment(
                component, journeyChainId, journeyStartedAt, assessedAt,
                uncappedTotalFare, committedFareBefore, committedFareAfter,
                committedFareAfter.compareTo(uncappedTotalFare) < 0,
                outsideTravelcardCoverage ? committedFareAfter.minus(committedFareBefore) : Money.ZERO,
                settledAtStation
        );
    }

    public JourneyFareAssessment withSettledAtStation(StationId station) {
        return new JourneyFareAssessment(component, journeyChainId, journeyStartedAt, assessedAt,
                uncappedTotalFare, committedFareBefore, committedFareAfter, capReducedCharge,
                outsideTravelcardCharge, Optional.of(station));
    }
}
