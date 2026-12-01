package uk.co.nemoshu.uk_ticketing_mod.core.oyster;

import java.time.Duration;

public record GatelineProcessingSettings(
        GatelineLinkageSet linkages,
        Duration inGatelineExitAbsorptionWindow
) {
    public static final GatelineProcessingSettings EMPTY = new GatelineProcessingSettings(
            GatelineLinkageSet.EMPTY,
            Duration.ZERO
    );

    public GatelineProcessingSettings {
        linkages = linkages == null ? GatelineLinkageSet.EMPTY : linkages;
        inGatelineExitAbsorptionWindow = inGatelineExitAbsorptionWindow == null
                ? Duration.ZERO
                : inGatelineExitAbsorptionWindow;
        if (inGatelineExitAbsorptionWindow.isNegative()) {
            throw new IllegalArgumentException("in-gateline exit absorption window must not be negative");
        }
    }
}
