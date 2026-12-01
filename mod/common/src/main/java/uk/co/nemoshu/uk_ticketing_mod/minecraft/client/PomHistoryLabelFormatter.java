package uk.co.nemoshu.uk_ticketing_mod.minecraft.client;

import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.PomHistoryRow;

import java.util.List;

final class PomHistoryLabelFormatter {
    private PomHistoryLabelFormatter() {
    }

    static List<String> format(List<PomHistoryRow> rows) {
        return (rows == null ? List.<PomHistoryRow>of() : rows).stream()
                .map(PomHistoryRow::action)
                .map(PomHistoryLabelFormatter::wrap)
                .toList();
    }

    private static String wrap(String action) {
        int separator = action.indexOf(" to ");
        if (separator > 0) {
            return action.substring(0, separator) + "\nto " + action.substring(separator + 4);
        }
        if (action.startsWith("Bus journey, route ")) {
            return "Bus journey,\n" + action.substring("Bus journey, ".length());
        }
        return action;
    }
}
