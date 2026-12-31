package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;

import java.util.List;

public record AdminFareDataDraftServiceEdge(
        String edgeId, String fromNodeId, String toNodeId, boolean directional,
        String serviceGroup, ZoneSet zonesTraversed, List<Integer> zoneSequence,
        int weight, List<String> tariffAttributes, boolean inService
) {
    public AdminFareDataDraftServiceEdge {
        zonesTraversed = zonesTraversed == null ? ZoneSet.empty() : zonesTraversed;
        zoneSequence = zoneSequence == null ? List.of() : List.copyOf(zoneSequence);
        tariffAttributes = tariffAttributes == null ? List.of() : List.copyOf(tariffAttributes);
    }

    public String zonesText() { return String.join(", ", zonesTraversed.numbers().stream().map(String::valueOf).toList()); }
    public String zoneSequenceText() { return String.join(", ", zoneSequence.stream().map(String::valueOf).toList()); }
    public String tariffAttributesText() { return AdminIdentifierList.format(tariffAttributes); }
}
