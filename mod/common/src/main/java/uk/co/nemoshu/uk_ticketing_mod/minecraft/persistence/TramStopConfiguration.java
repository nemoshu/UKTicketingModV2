package uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence;

public record TramStopConfiguration(
        String stopId,
        String displayName,
        boolean available
) {
    public TramStopConfiguration {
        stopId = BusRouteConfiguration.normaliseIdentifier(stopId, "tram stop id");
        displayName = displayName == null || displayName.isBlank() ? stopId : displayName.trim();
    }
}
