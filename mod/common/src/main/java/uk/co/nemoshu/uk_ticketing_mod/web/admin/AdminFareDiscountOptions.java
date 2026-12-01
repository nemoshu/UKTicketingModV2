package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.ConcessionClassConfiguration;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class AdminFareDiscountOptions {
    private AdminFareDiscountOptions() {
    }

    public static List<AdminFareDiscountOption> build(
            List<ConcessionClassConfiguration> configuredClasses,
            List<AdminFareDataDraftFareTableEntry> draftEntries
    ) {
        Map<String, List<ConcessionClassConfiguration>> configuredByEntitlement = new LinkedHashMap<>();
        configuredByEntitlement.put(DiscountEntitlement.ADULT.value(), new ArrayList<>(List.of(
                ConcessionClassConfiguration.ADULT
        )));
        for (ConcessionClassConfiguration configured : configuredClasses == null ? List.<ConcessionClassConfiguration>of() : configuredClasses) {
            configuredByEntitlement.computeIfAbsent(
                    configured.discountEntitlement().value(),
                    ignored -> new ArrayList<>()
            ).add(configured);
        }

        List<AdminFareDiscountOption> options = new ArrayList<>();
        configuredByEntitlement.forEach((entitlement, classes) -> {
            List<String> labels = classes.stream()
                    .distinct()
                    .sorted(Comparator.comparing(ConcessionClassConfiguration::displayName)
                            .thenComparing(ConcessionClassConfiguration::id))
                    .map(value -> value.displayName() + (value.available() ? "" : " (unavailable for issue)"))
                    .toList();
            options.add(new AdminFareDiscountOption(
                    entitlement,
                    String.join(", ", labels) + " (" + entitlement + ")"
            ));
        });

        Map<String, AdminFareDiscountOption> deduplicated = new LinkedHashMap<>();
        options.forEach(option -> deduplicated.put(option.value(), option));
        for (AdminFareDataDraftFareTableEntry entry : draftEntries == null
                ? List.<AdminFareDataDraftFareTableEntry>of()
                : draftEntries) {
            deduplicated.putIfAbsent(
                    entry.discount(),
                    new AdminFareDiscountOption(
                            entry.discount(),
                            "Legacy draft value (" + entry.discount() + ")"
                    )
            );
        }
        return List.copyOf(deduplicated.values());
    }
}
