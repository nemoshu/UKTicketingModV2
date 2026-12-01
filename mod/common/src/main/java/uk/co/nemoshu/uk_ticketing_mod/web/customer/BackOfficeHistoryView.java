package uk.co.nemoshu.uk_ticketing_mod.web.customer;

import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public record BackOfficeHistoryView(
        List<BackOfficeHistoryPeriod> periods,
        BackOfficeHistoryPeriod selectedPeriod,
        List<BackOfficeHistoryItem> items,
        Map<LocalDate, Money> dailyTotals
) {
    public BackOfficeHistoryView(List<BackOfficeHistoryPeriod> periods, BackOfficeHistoryPeriod selectedPeriod,
            List<BackOfficeHistoryItem> items) {
        this(periods, selectedPeriod, items, totals(items == null ? List.of() : items));
    }

    public static BackOfficeHistoryView fromCompleteHistory(List<BackOfficeHistoryPeriod> periods,
            BackOfficeHistoryPeriod selectedPeriod, List<BackOfficeHistoryItem> completeHistory) {
        List<BackOfficeHistoryItem> visible = completeHistory.stream()
                .filter(item -> item.interactionTimes().stream().anyMatch(time ->
                        !time.isBefore(selectedPeriod.startInclusive()) && time.isBefore(selectedPeriod.endExclusive())))
                .toList();
        Map<LocalDate, Money> totals = totals(completeHistory);
        totals.keySet().retainAll(visible.stream().map(BackOfficeHistoryItem::railwayDate).toList());
        return new BackOfficeHistoryView(periods, selectedPeriod, visible, totals);
    }

    private static Map<LocalDate, Money> totals(List<BackOfficeHistoryItem> items) {
        Map<LocalDate, Money> totals = new HashMap<>();
        items.forEach(item -> item.journeyCharge().ifPresent(charge ->
                totals.merge(item.railwayDate(), charge, Money::plus)));
        return totals;
    }

    public BackOfficeHistoryView {
        if (selectedPeriod == null) {
            throw new IllegalArgumentException("selected history period must not be null");
        }
        periods = periods == null ? List.of() : List.copyOf(periods);
        items = items == null ? List.of() : List.copyOf(items);
        dailyTotals = dailyTotals == null ? Map.of() : Map.copyOf(dailyTotals);
    }
}
