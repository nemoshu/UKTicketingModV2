package uk.co.nemoshu.uk_ticketing_mod.presentation;

/** Transaction LEDs, distinct from a gate's fixed direction roundels. */
public final class ValidationIndicatorPresentation {
    public static final int FEEDBACK_TICKS = 60;

    public enum State {
        OFF(0), AMBER(0xffb500), GREEN(0x35ff61), RED(0xff3535);

        private final int rgb;

        State(int rgb) { this.rgb = rgb; }

        public int rgb() { return rgb; }
    }

    private ValidationIndicatorPresentation() { }

    public static State state(int resultCode, boolean emergencyFare,
                              long receiptTick, long currentTick) {
        // Sixty game ticks is a presentation choice, not a claimed TfL timing.
        if (receiptTick >= 0 && currentTick >= receiptTick && currentTick - receiptTick < FEEDBACK_TICKS) {
            if (resultCode > 0) return State.RED;
            if (resultCode == 0) {
                if (emergencyFare && (currentTick - receiptTick) / 5 % 2 != 0) return State.OFF;
                return State.GREEN;
            }
        }
        return State.AMBER;
    }
}
