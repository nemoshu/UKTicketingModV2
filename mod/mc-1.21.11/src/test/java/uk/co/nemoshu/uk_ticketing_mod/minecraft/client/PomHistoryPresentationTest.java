package uk.co.nemoshu.uk_ticketing_mod.minecraft.client;

import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.PomHistoryRow;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.PomJourneyHistoryProjector;
import org.junit.jupiter.api.Test;
import org.joml.Vector2ic;

import java.util.List;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class PomHistoryPresentationTest {
    private static final int SCREEN_X = 38;
    private static final int SCREEN_Y = 24;

    @Test
    void returnsTheCompleteActionForTheHoveredHistoryRow() {
        String completeAction = "Oakfield to Riverside via Central Interchange";
        List<PomHistoryRow> rows = List.of(row(completeAction), row("Route 24"));

        assertEquals(
                completeAction,
                PomHistoryPresentation.hoveredAction(rows, SCREEN_X + 10, SCREEN_Y + 56, SCREEN_X, SCREEN_Y)
                        .orElseThrow()
        );
        assertEquals(
                "Route 24",
                PomHistoryPresentation.hoveredAction(rows, SCREEN_X + 281, SCREEN_Y + 85, SCREEN_X, SCREEN_Y)
                        .orElseThrow()
        );
    }

    @Test
    void rejectsHeadersEmptySpaceAndPointsOutsideTheTable() {
        List<PomHistoryRow> rows = List.of(row("Oakfield to Riverside"));

        assertTrue(PomHistoryPresentation.hoveredAction(rows, SCREEN_X + 10, SCREEN_Y + 47, SCREEN_X, SCREEN_Y).isEmpty());
        assertTrue(PomHistoryPresentation.hoveredAction(rows, SCREEN_X + 282, SCREEN_Y + 48, SCREEN_X, SCREEN_Y).isEmpty());
        assertTrue(PomHistoryPresentation.hoveredAction(rows, SCREEN_X + 10, SCREEN_Y + 71, SCREEN_X, SCREEN_Y).isEmpty());
        assertTrue(PomHistoryPresentation.hoveredAction(List.of(), SCREEN_X + 10, SCREEN_Y + 48, SCREEN_X, SCREEN_Y).isEmpty());
    }

    @Test
    void boundsWrappedTooltipContentInsideTheMinimumGuiWidth() {
        assertEquals(240, PomHistoryPresentation.tooltipWrapWidth(320));
        assertEquals(176, PomHistoryPresentation.tooltipWrapWidth(200));
        assertEquals(1, PomHistoryPresentation.tooltipWrapWidth(20));
    }

    @Test
    void reservesSeparateStatusAndFooterRows() {
        assertTrue(PomScreenLayout.reservedRowsDoNotOverlap());
        assertTrue(PomScreenLayout.ADMIN_STATUS_Y > 86 + 20);
        assertTrue(PomScreenLayout.ADMIN_STATUS_Y + 8 * 9 <= PomScreenLayout.FOOTER_Y);
        assertEquals(72, PomScreenLayout.centeredOffset(148));
        assertEquals(196, PomScreenLayout.rightAlignedOffset(232, 36));
        assertTrue(PomScreenLayout.HISTORY_ACTION_X + PomScreenLayout.HISTORY_ACTION_WIDTH <= PomScreenLayout.HISTORY_CAP_X);
        assertTrue(PomScreenLayout.HISTORY_CAP_X + PomScreenLayout.HISTORY_CAP_SIZE
                < PomScreenLayout.HISTORY_CHARGE_RIGHT - PomScreenLayout.HISTORY_CHARGE_WIDTH);
        assertTrue(PomScreenLayout.HISTORY_CHARGE_RIGHT
                < PomScreenLayout.HISTORY_BALANCE_RIGHT - PomScreenLayout.HISTORY_BALANCE_WIDTH);
        assertTrue(PomScreenLayout.HISTORY_JOURNEY_LINE_HEIGHT * 2
                * PomScreenLayout.HISTORY_JOURNEY_TEXT_SCALE <= PomScreenLayout.HISTORY_ROW_HEIGHT);
        assertTrue(PomScreenLayout.HISTORY_FIRST_ROW_Y + PomJourneyHistoryProjector.MAX_ROWS * PomScreenLayout.HISTORY_ROW_HEIGHT
                <= PomScreenLayout.STATUS_Y);
    }

    @Test
    void cappedTooltipRetainsFullJourneyAndExplainsTheMarker() {
        String action = "Oakfield to Riverside via Central Interchange";
        PomHistoryRow capped = new PomHistoryRow("", "", action, "", "", true);
        assertEquals(action + "\nCapped: A cap reduced this journey charge.",
                PomHistoryPresentation.hoveredAction(List.of(capped), SCREEN_X + 188, SCREEN_Y + 56, SCREEN_X, SCREEN_Y).orElseThrow());
    }

    @Test
    void vanillaTooltipPositionerKeepsMinimumGuiHistoryEdgesOnScreen() {
        int screenWidth = 320;
        int screenHeight = 240;
        int tooltipWidth = PomHistoryPresentation.tooltipWrapWidth(screenWidth);
        int threeLineTooltipHeight = 30;
        int panelX = PomScreenLayout.centeredPanelX(screenWidth);
        int panelY = PomScreenLayout.centeredPanelY(screenHeight);
        int historyLeft = panelX + PomScreenLayout.HISTORY_TABLE_X;
        int historyRight = historyLeft + PomScreenLayout.HISTORY_TABLE_WIDTH - 1;
        int historyTop = panelY + PomScreenLayout.HISTORY_FIRST_ROW_Y;
        int historyBottom = historyTop
                + PomJourneyHistoryProjector.MAX_ROWS * PomScreenLayout.HISTORY_ROW_HEIGHT - 1;
        int[][] historyEdges = {
                {historyLeft, historyTop},
                {historyRight, historyTop},
                {historyLeft, historyBottom},
                {historyRight, historyBottom}
        };

        assertEquals(24, historyLeft);
        assertEquals(295, historyRight);
        assertEquals(60, historyTop);
        assertEquals(179, historyBottom);

        for (int[] edge : historyEdges) {
            Vector2ic position = DefaultTooltipPositioner.INSTANCE.positionTooltip(
                    screenWidth,
                    screenHeight,
                    edge[0],
                    edge[1],
                    tooltipWidth,
                    threeLineTooltipHeight
            );

            assertTrue(position.x() >= 0);
            assertTrue(position.x() + tooltipWidth <= screenWidth);
            assertTrue(position.y() >= 0);
            assertTrue(position.y() + threeLineTooltipHeight <= screenHeight);
        }
    }

    private static PomHistoryRow row(String action) {
        return new PomHistoryRow("", "", action, "", "");
    }

    @Test
    void capBitmapIsCircularWithAnUpwardArrowAndFitsItsReservedCell() {
        assertEquals(PomScreenLayout.HISTORY_CAP_SIZE, PomHistoryPresentation.CAP_ICON.size());
        assertTrue(PomHistoryPresentation.CAP_ICON.stream().allMatch(row -> row.length() == PomScreenLayout.HISTORY_CAP_SIZE));
        assertEquals("  ggggg  ", PomHistoryPresentation.CAP_ICON.get(0));
        assertEquals(" gggwggg ", PomHistoryPresentation.CAP_ICON.get(1));
        assertEquals("ggwwwwwgg", PomHistoryPresentation.CAP_ICON.get(3));
        assertEquals('w', PomHistoryPresentation.CAP_ICON.get(6).charAt(4));
    }

    @Test
    void onlyMissingTouchTextIsRedOnAnIncompleteRow() {
        var text = PomHistoryPresentation.actionLine("to [No touch-out]", true);
        assertEquals("to [No touch-out]", text.getString());
        assertEquals(PomHistoryPresentation.MISSING_TOUCH_TEXT, text.getSiblings().get(1).getStyle().getColor().getValue());
        assertEquals(null, text.getSiblings().get(0).getStyle().getColor());
        assertEquals(null, PomHistoryPresentation.actionLine("[No touch-in]", false).getStyle().getColor());
    }
}
