package uk.co.nemoshu.uk_ticketing_mod.web.service;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.DefaultFareFinderCore;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.FareDataJsonCodec;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.FareDataSnapshot;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.JsonFareDataRepository;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.SingleFareQuery;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.TravelcardContext;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraft;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminValidationMessage;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class AdminFareDataDraftPreviewService {
    private final AdminFareDataDraftService drafts;
    private final FareDataJsonCodec codec = new FareDataJsonCodec();

    public AdminFareDataDraftPreviewService(AdminFareDataDraftService drafts) {
        this.drafts = drafts;
    }

    public Preview preview(
            String draftId,
            String origin,
            String destination,
            String discount,
            LocalDate queryDate,
            boolean query
    ) {
        AdminFareDataDraft draft = drafts.draft(draftId)
                .orElseThrow(() -> new IllegalArgumentException("Fare data draft is not recognised."));
        List<AdminValidationMessage> defects = drafts.validateDraft(draftId);
        if (!defects.isEmpty()) {
            return new Preview(draft, List.of(), List.of(), defects, null);
        }
        FareDataSnapshot snapshot = codec.decodeStrictAdminSubmission(draft.snapshotCopy());
        List<PublicFareFinderInputService.Option> stations = snapshot.stations().stream()
                .sorted(Comparator.comparing(value -> value.name().toLowerCase(java.util.Locale.ROOT)))
                .map(value -> new PublicFareFinderInputService.Option(
                        value.stationId().value(), value.name() + " (" + value.stationId().value() + ")"
                ))
                .toList();
        Map<String, PublicFareFinderInputService.Option> discounts = new LinkedHashMap<>();
        discounts.put("adult", new PublicFareFinderInputService.Option("adult", "Adult"));
        drafts.draftFareTableEntries(draftId).forEach(value -> discounts.putIfAbsent(
                value.discount(),
                new PublicFareFinderInputService.Option(value.discount(), value.discount())
        ));
        if (!query) {
            return new Preview(draft, stations, List.copyOf(discounts.values()), List.of(), null);
        }
        StationId originId = requireStation(stations, origin, "origin");
        StationId destinationId = requireStation(stations, destination, "destination");
        String selectedDiscount = discount == null || discount.isBlank() ? "adult" : discount.trim();
        if (!discounts.containsKey(selectedDiscount)) {
            throw new IllegalArgumentException("The selected passenger type is not recognised.");
        }
        var result = new DefaultFareFinderCore(new JsonFareDataRepository(List.of(snapshot))).querySingleFare(
                new SingleFareQuery(
                        originId,
                        destinationId,
                        queryDate,
                        new DiscountEntitlement(selectedDiscount),
                        TravelcardContext.NONE
                )
        );
        Map<StationId, String> names = new LinkedHashMap<>();
        snapshot.stations().forEach(value -> names.put(value.stationId(), value.name()));
        return new Preview(
                draft,
                stations,
                List.copyOf(discounts.values()),
                List.of(),
                new PublicSingleFareResult(result, Map.of(), names)
        );
    }

    private static StationId requireStation(
            List<PublicFareFinderInputService.Option> options,
            String value,
            String role
    ) {
        return options.stream()
                .filter(option -> option.value().equals(value))
                .findFirst()
                .map(option -> new StationId(option.value()))
                .orElseThrow(() -> new IllegalArgumentException("The selected " + role + " station is not recognised."));
    }

    public record Preview(
            AdminFareDataDraft draft,
            List<PublicFareFinderInputService.Option> stationOptions,
            List<PublicFareFinderInputService.Option> discountOptions,
            List<AdminValidationMessage> defects,
            PublicSingleFareResult result
    ) {
    }
}
