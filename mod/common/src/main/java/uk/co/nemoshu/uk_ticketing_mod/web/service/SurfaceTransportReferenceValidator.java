package uk.co.nemoshu.uk_ticketing_mod.web.service;

public interface SurfaceTransportReferenceValidator {
    void requireKnownBusRoute(String routeId);

    void requireKnownTramStop(String stopId);

    static SurfaceTransportReferenceValidator allowAny() {
        return new SurfaceTransportReferenceValidator() {
            @Override
            public void requireKnownBusRoute(String routeId) {
            }

            @Override
            public void requireKnownTramStop(String stopId) {
            }
        };
    }
}
