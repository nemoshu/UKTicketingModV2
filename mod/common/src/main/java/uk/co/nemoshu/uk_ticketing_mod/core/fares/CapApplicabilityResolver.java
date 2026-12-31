package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public final class CapApplicabilityResolver {
    List<CapApplicabilityWindow> resolve(
            CapIdentityDefinition definition,
            ZoneSet capZones,
            LocalDate date,
            Set<LocalDate> publicHolidays
    ) {
        List<CapApplicabilityRule> rules = definition.applicabilityRules();
        for (CapDateOverride override : definition.dateOverrides()) {
            if (override.date().equals(date)) {
                rules = override.applicabilityRules();
                break;
            }
        }

        List<CapApplicabilityWindow> result = new ArrayList<>();
        for (CapApplicabilityRule rule : rules) {
            if (!matchesCalendar(rule.calendarSelectors(), date, publicHolidays)) {
                continue;
            }
            List<CapJourneyApplicability> eligibleJourneys = rule.eligibleJourneys().stream()
                    .filter(journey -> journey.capZoneCondition() == CapZoneCondition.ANY
                            || (journey.capZoneCondition() == CapZoneCondition.CAP_HAS_ZONES && !capZones.isEmpty()))
                    .toList();
            if (eligibleJourneys.isEmpty()) {
                continue;
            }
            result.add(new CapApplicabilityWindow(
                    rule.id(),
                    eligibleJourneys,
                    date,
                    parseRailwayTime(rule.startRailwayTime()),
                    parseRailwayTime(rule.endRailwayTime()),
                    rule.farePeakStatuses(),
                    rule.originStations(),
                    rule.originStationGroups(),
                    rule.reason()
            ));
        }
        return List.copyOf(result);
    }

    public static LocalTime parseRailwayTime(String value) {
        String normalized = value.endsWith("_NEXT_DAY") ? value.substring(0, value.length() - "_NEXT_DAY".length()) : value;
        try {
            return LocalTime.parse(normalized);
        } catch (RuntimeException exception) {
            throw new SnapshotValidationException("invalid railway time: " + value, exception);
        }
    }

    private static boolean matchesCalendar(Set<String> selectors, LocalDate date, Set<LocalDate> publicHolidays) {
        if (selectors.contains("ANY")) {
            return true;
        }
        boolean publicHoliday = publicHolidays.contains(date);
        DayOfWeek day = date.getDayOfWeek();
        if (selectors.contains("PUBLIC_HOLIDAY") && publicHoliday) {
            return true;
        }
        if (selectors.contains("SATURDAY") && day == DayOfWeek.SATURDAY) {
            return true;
        }
        if (selectors.contains("SUNDAY") && day == DayOfWeek.SUNDAY) {
            return true;
        }
        return selectors.contains("WEEKDAY_NON_PUBLIC_HOLIDAY")
                && !publicHoliday
                && day != DayOfWeek.SATURDAY
                && day != DayOfWeek.SUNDAY;
    }
}
