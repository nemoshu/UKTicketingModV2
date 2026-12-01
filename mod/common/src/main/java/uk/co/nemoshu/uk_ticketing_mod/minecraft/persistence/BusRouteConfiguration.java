package uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence;

public record BusRouteConfiguration(
        String routeId,
        String displayName,
        boolean available
) {
    public BusRouteConfiguration {
        routeId = normaliseIdentifier(routeId, "bus route id");
        displayName = displayName == null || displayName.isBlank() ? routeId : displayName.trim();
    }

    public static String normaliseIdentifier(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(label + " must not be blank");
        }
        String normalised = value.trim();
        if (!normalised.matches("[A-Za-z0-9_.-]+")) {
            throw new IllegalArgumentException(label + " must contain only letters, numbers, dots, underscores, and hyphens");
        }
        return normalised;
    }
}
