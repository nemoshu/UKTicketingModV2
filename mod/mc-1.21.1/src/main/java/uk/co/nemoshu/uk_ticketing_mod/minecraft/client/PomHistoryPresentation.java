package uk.co.nemoshu.uk_ticketing_mod.minecraft.client;

import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.PomHistoryRow;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

final class PomHistoryPresentation {
    private static final int TOOLTIP_SCREEN_MARGIN = 12;
    private static final int MAX_TOOLTIP_WIDTH = 240;
    static final int INCOMPLETE_BACKGROUND = 0xFFFFE36A;
    static final int INCOMPLETE_TEXT = 0x202020;
    static final int MISSING_TOUCH_TEXT = 0xB00020;
    static final int CAP_GREEN = 0xFF208A3D;
    // Nine-pixel circular cap indicator, with a contrasting upward arrow.
    static final List<String> CAP_ICON = List.of(
            "  ggggg  ", " gggwggg ", "gggwwwggg", "ggwwwwwgg", "ggggwgggg",
            "ggggwgggg", "ggggwgggg", " ggggggg ", "  ggggg  "
    );

    private PomHistoryPresentation() {
    }

    static Component actionLine(String value, boolean incomplete) {
        if (!incomplete) {
            return Component.literal(value);
        }
        MutableComponent result = Component.empty();
        int from = 0;
        for (int index = 0; index < value.length(); index++) {
            if (value.startsWith("[No touch-in]", index) || value.startsWith("[No touch-out]", index)) {
                int end = value.indexOf(']', index) + 1;
                result.append(Component.literal(value.substring(from, index)));
                result.append(Component.literal(value.substring(index, end)).withStyle(style -> style.withColor(MISSING_TOUCH_TEXT)));
                from = end;
                index = end - 1;
            }
        }
        return result.append(Component.literal(value.substring(from)));
    }

    static Optional<String> hoveredAction(
            List<PomHistoryRow> rows,
            int mouseX,
            int mouseY,
            int screenX,
            int screenY
    ) {
        List<PomHistoryRow> safeRows = rows == null ? List.of() : rows;
        int tableX = screenX + PomScreenLayout.HISTORY_TABLE_X;
        int firstRowY = screenY + PomScreenLayout.HISTORY_FIRST_ROW_Y;
        if (mouseX < tableX || mouseX >= tableX + PomScreenLayout.HISTORY_TABLE_WIDTH
                || mouseY < firstRowY
                || mouseY >= firstRowY + safeRows.size() * PomScreenLayout.HISTORY_ROW_HEIGHT) {
            return Optional.empty();
        }
        PomHistoryRow row = safeRows.get((mouseY - firstRowY) / PomScreenLayout.HISTORY_ROW_HEIGHT);
        String action = row.action();
        if (row.capReducedCharge()) {
            action += "\nCapped: A cap reduced this journey charge.";
        }
        return action.isBlank() ? Optional.empty() : Optional.of(action);
    }

    static int tooltipWrapWidth(int screenWidth) {
        return Math.max(1, Math.min(MAX_TOOLTIP_WIDTH, screenWidth - TOOLTIP_SCREEN_MARGIN * 2));
    }
}
