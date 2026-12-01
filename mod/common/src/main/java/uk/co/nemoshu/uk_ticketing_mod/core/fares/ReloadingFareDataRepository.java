package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Optional;

public final class ReloadingFareDataRepository implements FareDataRepository {
    private final Path baseDirectory;

    public ReloadingFareDataRepository(Path baseDirectory) {
        if (baseDirectory == null) {
            throw new IllegalArgumentException("base directory must not be null");
        }
        this.baseDirectory = baseDirectory;
    }

    @Override
    public Optional<FareDataSnapshot> snapshotFor(LocalDate date) {
        return new JsonFareDataRepository(baseDirectory).snapshotFor(date);
    }
}
