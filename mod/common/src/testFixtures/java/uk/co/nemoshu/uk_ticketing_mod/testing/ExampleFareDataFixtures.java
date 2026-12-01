package uk.co.nemoshu.uk_ticketing_mod.testing;

import uk.co.nemoshu.uk_ticketing_mod.core.fares.DefaultFareFinderCore;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.FareDataJsonCodec;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.FareDataSnapshot;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.JsonFareDataRepository;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminConfigurationBundle;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminSubmissionResult;
import uk.co.nemoshu.uk_ticketing_mod.web.service.AdminConfigurationBundleCodec;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

public final class ExampleFareDataFixtures {
    private static final String BUNDLE_RESOURCE = "/v1-migrated-configuration-bundle.json";
    private static final String NETWORK_REPORT_RESOURCE = "/v1-migrated-network-report.json";

    private ExampleFareDataFixtures() {
    }

    public static String bundleJson() {
        return resource(BUNDLE_RESOURCE, "example configuration bundle");
    }

    public static String networkReportJson() {
        return resource(NETWORK_REPORT_RESOURCE, "example network report");
    }

    private static String resource(String resource, String description) {
        try (InputStream stream = ExampleFareDataFixtures.class.getResourceAsStream(resource)) {
            if (stream == null) {
                throw new IllegalStateException(description + " resource is missing");
            }
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new UncheckedIOException("could not read " + description, exception);
        }
    }

    public static AdminConfigurationBundle bundle() {
        AdminSubmissionResult<AdminConfigurationBundle> decoded =
                new AdminConfigurationBundleCodec().decode(bundleJson());
        if (!decoded.accepted()) {
            throw new IllegalStateException("example configuration bundle is invalid: " + decoded.messages());
        }
        return decoded.value().orElseThrow();
    }

    public static FareDataSnapshot snapshot() {
        return new FareDataJsonCodec().decode(bundle().fareDataSnapshots().orElseThrow().get(0));
    }

    public static DefaultFareFinderCore fareFinder() {
        return new DefaultFareFinderCore(new JsonFareDataRepository(List.of(snapshot())));
    }
}
