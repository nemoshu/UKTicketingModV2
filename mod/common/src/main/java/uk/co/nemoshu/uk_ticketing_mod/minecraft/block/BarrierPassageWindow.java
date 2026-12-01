package uk.co.nemoshu.uk_ticketing_mod.minecraft.block;

import java.util.UUID;

public final class BarrierPassageWindow {
    private UUID opener;
    private long timeoutTick;
    private boolean entered;

    public void open(UUID opener, long currentTick, int timeoutTicks) {
        if (opener == null || timeoutTicks <= 0) {
            throw new IllegalArgumentException("an opener and a positive timeout are required");
        }
        this.opener = opener;
        this.timeoutTick = currentTick + timeoutTicks;
        this.entered = false;
    }

    public UUID opener() {
        return opener;
    }

    public boolean shouldClose(long currentTick, boolean openerInPassage, boolean passageOccupied) {
        if (opener == null) {
            return !passageOccupied;
        }
        entered |= openerInPassage;
        return !passageOccupied && ((entered && !openerInPassage) || currentTick >= timeoutTick);
    }

    public void clear() {
        opener = null;
        entered = false;
    }
}
