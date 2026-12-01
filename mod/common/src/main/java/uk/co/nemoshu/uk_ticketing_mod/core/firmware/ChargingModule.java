package uk.co.nemoshu.uk_ticketing_mod.core.firmware;

public interface ChargingModule {
    ChargingOutcome process(ChargingQuery query);
}
