package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import java.time.LocalDate;
import java.util.Optional;

public interface FareDataRepository {
    Optional<FareDataSnapshot> snapshotFor(LocalDate date);
}
