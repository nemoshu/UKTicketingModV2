package uk.co.nemoshu.uk_ticketing_mod.minecraft.service;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;

import java.util.List;

public interface PomHistoryEventRepository {
    void append(PomHistoryEvent event);

    List<PomHistoryEvent> recentFor(CardNumber cardNumber, int limit);
}
