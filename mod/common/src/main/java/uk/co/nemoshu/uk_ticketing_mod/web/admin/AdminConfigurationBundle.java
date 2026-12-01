package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineProcessingSettings;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.BusRouteConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.ConcessionClassConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TramStopConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TravelcardProductConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.ValidationDeviceConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.WebAdminAccount;
import com.google.gson.JsonObject;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public record AdminConfigurationBundle(
        Optional<Instant> exportedAt,
        Optional<List<WebAdminAccount>> administratorAccounts,
        Optional<List<JsonObject>> fareDataSnapshots,
        Optional<List<TravelcardProductConfiguration>> travelcardProducts,
        Optional<List<ConcessionClassConfiguration>> concessionClasses,
        Optional<List<BusRouteConfiguration>> busRoutes,
        Optional<List<TramStopConfiguration>> tramStops,
        Optional<List<ValidationDeviceConfiguration>> validationDevices,
        Optional<GatelineProcessingSettings> gatelineSettings
) {
    public AdminConfigurationBundle {
        exportedAt = exportedAt == null ? Optional.empty() : exportedAt;
        administratorAccounts = optionalList(administratorAccounts);
        fareDataSnapshots = fareDataSnapshots == null
                ? Optional.empty()
                : optionalList(fareDataSnapshots.map(values -> values.stream()
                        .map(value -> value.deepCopy().getAsJsonObject())
                        .toList()));
        travelcardProducts = optionalList(travelcardProducts);
        concessionClasses = optionalList(concessionClasses);
        busRoutes = optionalList(busRoutes);
        tramStops = optionalList(tramStops);
        validationDevices = optionalList(validationDevices);
        gatelineSettings = gatelineSettings == null ? Optional.empty() : gatelineSettings;
    }

    private static <T> Optional<List<T>> optionalList(Optional<List<T>> values) {
        if (values == null || values.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(List.copyOf(values.get()));
    }
}
