package uk.co.nemoshu.uk_ticketing_mod.web;

public record WebConfig(
        int schemaVersion,
        boolean enabled,
        String host,
        int port,
        String basePath
) {
    public static final int SCHEMA_VERSION = 1;

    public WebConfig {
        if (schemaVersion != SCHEMA_VERSION) {
            throw new IllegalArgumentException("unsupported web config schema version");
        }
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("web host must not be blank");
        }
        if (port <= 0 || port > 65_535) {
            throw new IllegalArgumentException("web port must be between 1 and 65535");
        }
        // Only the root is supported: the pages link to absolute routes, so any other base path breaks them.
        if (!"/".equals(basePath)) {
            throw new IllegalArgumentException("web base path must be /");
        }
    }

    public static WebConfig defaults() {
        return new WebConfig(SCHEMA_VERSION, true, "127.0.0.1", 8765, "/");
    }
}
