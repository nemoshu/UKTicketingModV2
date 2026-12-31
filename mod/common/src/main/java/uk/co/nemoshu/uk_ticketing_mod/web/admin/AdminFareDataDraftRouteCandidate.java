package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

public record AdminFareDataDraftRouteCandidate(
        String candidateId,
        String originStationId,
        String destinationStationId,
        String routeId,
        String routingType,
        String description,
        ZoneSet zones,
        List<Integer> zoneSequence,
        Optional<Integer> lowZone,
        Optional<Integer> highZone,
        String fareScaleId,
        List<String> tariffAttributes,
        String pathSignature,
        List<String> enRouteStationIds,
        String source,
        int evidenceRequirementGroupCount,
        int mjtOverrideCount
) {
    public AdminFareDataDraftRouteCandidate {
        if (candidateId == null || candidateId.isBlank()) {
            throw new IllegalArgumentException("draft route candidate id must not be null or blank");
        }
        candidateId = candidateId.trim();
        originStationId = required(originStationId, "origin station id");
        destinationStationId = required(destinationStationId, "destination station id");
        routeId = required(routeId, "route id");
        routingType = required(routingType, "routing type");
        description = description == null || description.isBlank() ? routeId : description.trim();
        if (zones == null || zones.isEmpty()) {
            throw new IllegalArgumentException("draft route candidate zones must not be empty");
        }
        zoneSequence = zoneSequence == null ? List.of() : List.copyOf(zoneSequence);
        if (zoneSequence.stream().anyMatch(zone -> zone == null || zone <= 0)) {
            throw new IllegalArgumentException("draft route candidate zone sequence must contain positive zones");
        }
        lowZone = lowZone == null ? Optional.empty() : lowZone;
        highZone = highZone == null ? Optional.empty() : highZone;
        lowZone.ifPresent(zone -> requirePositive(zone, "low zone"));
        highZone.ifPresent(zone -> requirePositive(zone, "high zone"));
        if (lowZone.isPresent() && highZone.isPresent() && lowZone.get() > highZone.get()) {
            throw new IllegalArgumentException("draft route candidate low zone must not exceed high zone");
        }
        fareScaleId = fareScaleId == null ? "" : fareScaleId.trim();
        tariffAttributes = tariffAttributes == null ? List.of() : List.copyOf(tariffAttributes);
        pathSignature = pathSignature == null || pathSignature.isBlank()
                ? "catalogue:" + candidateId
                : pathSignature.trim();
        enRouteStationIds = enRouteStationIds == null ? List.of() : List.copyOf(enRouteStationIds);
        source = source == null || source.isBlank() ? "OPERATOR_TABLE" : source.trim();
        if (evidenceRequirementGroupCount < 0 || mjtOverrideCount < 0) {
            throw new IllegalArgumentException("draft route candidate nested field counts must not be negative");
        }
    }

    public String zonesText() {
        return zones.numbers().stream().map(String::valueOf).collect(Collectors.joining(", "));
    }

    public String zoneSequenceText() {
        return zoneSequence.stream().map(String::valueOf).collect(Collectors.joining(", "));
    }

    public String lowZoneText() {
        return lowZone.map(String::valueOf).orElse("");
    }

    public String highZoneText() {
        return highZone.map(String::valueOf).orElse("");
    }

    public String tariffAttributesText() {
        return AdminIdentifierList.format(tariffAttributes);
    }

    public String enRouteStationIdsText() {
        return AdminIdentifierList.format(enRouteStationIds);
    }

    private static String required(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("draft route candidate " + name + " must not be null or blank");
        }
        return value.trim();
    }

    private static void requirePositive(int value, String name) {
        if (value <= 0) {
            throw new IllegalArgumentException("draft route candidate " + name + " must be positive");
        }
    }
}
