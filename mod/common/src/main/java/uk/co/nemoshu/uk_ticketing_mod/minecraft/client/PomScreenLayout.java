package uk.co.nemoshu.uk_ticketing_mod.minecraft.client;

final class PomScreenLayout {
    static final int PANEL_WIDTH = 292;
    static final int PANEL_HEIGHT = 232;
    static final int STATUS_Y = 178;
    static final int ADMIN_STATUS_Y = 120;
    static final int STATUS_MAX_HEIGHT = 18;
    static final int FOOTER_Y = 202;

    static final int HISTORY_TABLE_X = 10;
    static final int HISTORY_TABLE_Y = 40;
    static final int HISTORY_TABLE_WIDTH = PANEL_WIDTH - HISTORY_TABLE_X * 2;
    static final int HISTORY_FIRST_ROW_Y = HISTORY_TABLE_Y + 16;
    static final int HISTORY_ROW_HEIGHT = 15;
    static final int HISTORY_DATE_X = HISTORY_TABLE_X;
    static final int HISTORY_TIME_X = 70;
    static final int HISTORY_CAP_X = 188;
    static final int HISTORY_CAP_SIZE = 9;
    static final int HISTORY_ACTION_X = 104;
    static final int HISTORY_ACTION_WIDTH = 80;
    static final float HISTORY_JOURNEY_TEXT_SCALE = 0.8F;
    static final int HISTORY_JOURNEY_LINE_HEIGHT = 9;
    static final int HISTORY_CHARGE_RIGHT = 236;
    static final int HISTORY_CHARGE_WIDTH = 36;
    static final int HISTORY_BALANCE_RIGHT = 282;
    static final int HISTORY_BALANCE_WIDTH = 40;

    private PomScreenLayout() {
    }

    static int centeredPanelX(int screenWidth) {
        return (screenWidth - PANEL_WIDTH) / 2;
    }

    static int centeredPanelY(int screenHeight) {
        return (screenHeight - PANEL_HEIGHT) / 2;
    }

    static int centeredOffset(int contentWidth) {
        return (PANEL_WIDTH - contentWidth) / 2;
    }

    static int rightAlignedOffset(int rightEdge, int textWidth) {
        return rightEdge - Math.max(0, textWidth);
    }

    static boolean reservedRowsDoNotOverlap() {
        return STATUS_Y + STATUS_MAX_HEIGHT <= FOOTER_Y && FOOTER_Y + 20 <= PANEL_HEIGHT;
    }
}
