package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CapIdentity;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TransportMode;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterCapCalculator;

import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class PublicFarePrices {
    private final Path fareDataDirectory;

    public PublicFarePrices(Path fareDataDirectory) {
        this.fareDataDirectory = fareDataDirectory;
    }

    public List<DatedCaps> railCaps(LocalDate date, DiscountEntitlement passenger, ZoneSet requested) {
        JsonFareDataRepository repository = new JsonFareDataRepository(fareDataDirectory);
        DefaultFareFinderCore finder = new DefaultFareFinderCore(repository);
        Map<LocalDate, FareDataSnapshot> editions = new LinkedHashMap<>();
        repository.snapshotFor(date).ifPresent(snapshot -> editions.put(date, snapshot));
        for (FareDataSnapshot snapshot : repository.snapshots()) {
            if (snapshot.validFrom().isAfter(date)) {
                editions.put(snapshot.validFrom(), snapshot);
            }
        }
        List<DatedCaps> results = new ArrayList<>();
        editions.forEach((effective, snapshot) -> {
            List<RailCap> caps = new ArrayList<>();
            for (CapIdentity identity : OysterCapCalculator.PUBLIC_CAP_IDENTITIES) {
                if (!OysterCapCalculator.BUS_TRAM_DAILY.equals(identity)) {
                    railCap(finder, snapshot, identity, effective, passenger, requested).ifPresent(caps::add);
                }
            }
            results.add(new DatedCaps(effective, List.copyOf(caps)));
        });
        return List.copyOf(results);
    }

    private Optional<RailCap> railCap(
            DefaultFareFinderCore finder, FareDataSnapshot snapshot, CapIdentity identity,
            LocalDate date, DiscountEntitlement passenger, ZoneSet requested
    ) {
        Optional<RailCap> exact = cap(finder, identity, date, passenger, requested);
        if (exact.isPresent()) {
            return exact;
        }
        return snapshot.capLevels().stream()
                .filter(level -> level.capIdentity().equals(identity) && level.discount().equals(passenger)
                        && !level.zones().equals(requested) && level.zones().containsAll(requested))
                .sorted(Comparator.comparing(CapLevelEntry::amount)
                        .thenComparingInt(level -> level.zones().zones().size())
                        .thenComparing(level -> level.zones().numbers().toString()))
                .map(level -> cap(finder, identity, date, passenger, level.zones()))
                .flatMap(Optional::stream)
                .findFirst();
    }

    private Optional<RailCap> cap(
            DefaultFareFinderCore finder, CapIdentity identity, LocalDate date,
            DiscountEntitlement passenger, ZoneSet zones
    ) {
        return finder.queryCapLevel(new CapLevelQuery(identity, Optional.of(new ZoneConfiguration(zones)), date, passenger))
                .candidates().stream().findFirst().map(price -> new RailCap(zones, price));
    }

    public SurfacePrices surfacePrices(LocalDate date) {
        JsonFareDataRepository repository = new JsonFareDataRepository(fareDataDirectory);
        DefaultFareFinderCore finder = new DefaultFareFinderCore(repository);
        return repository.snapshotFor(date).map(snapshot -> {
            List<SurfaceFare> fares = snapshot.busTramFares().stream()
                    .sorted(Comparator.comparing(fare -> fare.discount().value()))
                    .map(fare -> new SurfaceFare(fare.discount(), fare.mode(), fare.amount())).toList();
            List<SurfaceCap> caps = snapshot.capLevels().stream()
                    .filter(level -> OysterCapCalculator.BUS_TRAM_DAILY.equals(level.capIdentity()) && level.zones().isEmpty())
                    .sorted(Comparator.comparing(level -> level.discount().value()))
                    .flatMap(level -> finder.queryCapLevel(new CapLevelQuery(
                                    level.capIdentity(), Optional.empty(), date, level.discount())).candidates().stream()
                            .map(price -> new SurfaceCap(level.discount(), price.value())))
                    .toList();
            return new SurfacePrices(fares, caps, Optional.of(Duration.ofSeconds(snapshot.hopperWindowSeconds())));
        }).orElseGet(() -> new SurfacePrices(List.of(), List.of(), Optional.empty()));
    }

    public record RailCap(ZoneSet zones, Candidate<Money> price) {}

    public record DatedCaps(LocalDate date, List<RailCap> rows) {}

    public record SurfaceFare(DiscountEntitlement passenger, TransportMode mode, Money price) {}

    public record SurfaceCap(DiscountEntitlement passenger, Money price) {}

    public record SurfacePrices(List<SurfaceFare> fares, List<SurfaceCap> caps, Optional<Duration> hopperWindow) {}
}
