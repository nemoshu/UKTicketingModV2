package uk.co.nemoshu.uk_ticketing_mod.core.oyster;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceContext;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.FareFinderCore;

import java.time.Instant;
import java.util.List;

public record OysterInteractionQuery(
        OysterCardState cardState,
        DeviceContext deviceContext,
        Instant tapTime,
        List<FulInstruction> instructions,
        FareFinderCore fareFinder,
        GatelineProcessingSettings gatelineProcessingSettings
) {
    public OysterInteractionQuery(
            OysterCardState cardState,
            DeviceContext deviceContext,
            Instant tapTime,
            List<FulInstruction> instructions,
            FareFinderCore fareFinder
    ) {
        this(cardState, deviceContext, tapTime, instructions, fareFinder, GatelineProcessingSettings.EMPTY);
    }

    public OysterInteractionQuery {
        if (cardState == null || deviceContext == null || tapTime == null || fareFinder == null) {
            throw new IllegalArgumentException("Oyster interaction query required fields must not be null");
        }
        instructions = instructions == null ? List.of() : List.copyOf(instructions);
        gatelineProcessingSettings = gatelineProcessingSettings == null ? GatelineProcessingSettings.EMPTY : gatelineProcessingSettings;
    }
}
