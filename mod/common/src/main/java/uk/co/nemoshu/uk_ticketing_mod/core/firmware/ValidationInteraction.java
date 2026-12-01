package uk.co.nemoshu.uk_ticketing_mod.core.firmware;

import java.time.Instant;
import java.util.List;

public record ValidationInteraction(
        List<PresentedTicketingMedium> presentedMedia,
        DeviceConfiguration deviceConfiguration,
        Instant interactionTime
) {
    public ValidationInteraction {
        presentedMedia = presentedMedia == null ? List.of() : List.copyOf(presentedMedia);
        if (deviceConfiguration == null || interactionTime == null) {
            throw new IllegalArgumentException("validation interaction required fields must not be null");
        }
    }
}
