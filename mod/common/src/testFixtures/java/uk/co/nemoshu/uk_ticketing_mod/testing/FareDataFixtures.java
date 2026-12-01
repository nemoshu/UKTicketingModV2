package uk.co.nemoshu.uk_ticketing_mod.testing;

import uk.co.nemoshu.uk_ticketing_mod.core.fares.FareDataJsonCodec;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.FareDataSnapshot;
import com.google.gson.JsonParser;

public final class FareDataFixtures {
    public static final String BASE_SNAPSHOT = """
            {
              "schemaVersion": 1,
              "snapshotId": "2026-01-01",
              "validFrom": "2026-01-01",
              "fareScales": [
                {"id": "tfl_eus", "name": "TfL Euston", "family": "CURRENT_Z1_9"},
                {"id": "tfl_lu", "name": "TfL LU", "family": "CURRENT_Z1_9"},
                {"id": "tfl_ang", "name": "TfL Anglia", "family": "CURRENT_Z1_9"},
                {"id": "nr", "name": "National Rail", "family": "CURRENT_Z1_9"},
                {"id": "nr_t", "name": "National Rail Through TfL", "family": "CURRENT_Z1_9"}
              ],
              "stations": [
                {"id": "A", "name": "Station A", "zones": [1]},
                {"id": "B", "name": "Station B", "zones": [3]},
                {"id": "P", "name": "Station P", "zones": [2]},
                {"id": "Q", "name": "Station Q", "zones": [2]},
                {"id": "E", "name": "Station E", "zones": [5]},
                {"id": "X", "name": "Dual Zone X", "zones": [1, 2]},
                {"id": "Z10", "name": "Beyond Zone 9", "zones": [10]}
              ],
              "stationGroups": [
                {"id": "early_off_peak_cap_0910", "purpose": "CAP_APPLICABILITY", "stations": ["A"]}
              ],
              "transportNetwork": {
                "nodes": [
                  {"id": "A-lu", "station": "A", "kind": "PLATFORM_GROUP"},
                  {"id": "B-lu", "station": "B", "kind": "PLATFORM_GROUP"},
                  {"id": "B-nr", "station": "B", "kind": "PLATFORM_GROUP"},
                  {"id": "P-lu", "station": "P", "kind": "PLATFORM_GROUP"},
                  {"id": "P-nr", "station": "P", "kind": "PLATFORM_GROUP"},
                  {"id": "Q-nr", "station": "Q", "kind": "PLATFORM_GROUP"},
                  {"id": "E-lu", "station": "E", "kind": "PLATFORM_GROUP"},
                  {"id": "X-lu", "station": "X", "kind": "PLATFORM_GROUP"},
                  {"id": "Z10-nr", "station": "Z10", "kind": "PLATFORM_GROUP"}
                ],
                "serviceEdges": [
                  {
                    "id": "A-B-lu", "fromNode": "A-lu", "toNode": "B-lu", "directional": false,
                    "serviceGroup": "lu", "zonesTraversed": [1, 2, 3], "zoneSequence": [1, 2, 3],
                    "weight": 4, "tariffAttributes": ["tfl_lu_allowed"], "inService": true
                  },
                  {
                    "id": "A-P-lu", "fromNode": "A-lu", "toNode": "P-lu", "directional": false,
                    "serviceGroup": "lu", "zonesTraversed": [1, 2], "zoneSequence": [1, 2],
                    "weight": 2, "tariffAttributes": ["tfl_lu_allowed"], "inService": true
                  },
                  {
                    "id": "P-B-nr", "fromNode": "P-nr", "toNode": "B-nr", "directional": false,
                    "serviceGroup": "nr", "zonesTraversed": [2, 3], "zoneSequence": [2, 3],
                    "weight": 3, "tariffAttributes": ["nr_required", "tfl_lu_allowed"], "inService": true
                  },
                  {
                    "id": "Q-B-nr", "fromNode": "Q-nr", "toNode": "B-nr", "directional": false,
                    "serviceGroup": "nr", "zonesTraversed": [2, 3], "zoneSequence": [2, 3],
                    "weight": 3, "tariffAttributes": ["nr_required", "tfl_lu_allowed"], "inService": true
                  },
                  {
                    "id": "A-E-lu", "fromNode": "A-lu", "toNode": "E-lu", "directional": false,
                    "serviceGroup": "lu", "zonesTraversed": [1, 2, 3, 4, 5], "zoneSequence": [1, 2, 3, 4, 5],
                    "weight": 8, "tariffAttributes": ["tfl_lu_allowed"], "inService": true
                  },
                  {
                    "id": "X-B-lu", "fromNode": "X-lu", "toNode": "B-lu", "directional": false,
                    "serviceGroup": "lu", "zonesTraversed": [1, 2, 3], "zoneSequence": [1, 2, 3],
                    "weight": 4, "tariffAttributes": ["tfl_lu_allowed"], "inService": true
                  },
                  {
                    "id": "A-Z10-nr", "fromNode": "A-lu", "toNode": "Z10-nr", "directional": false,
                    "serviceGroup": "nr", "zonesTraversed": [1, 10], "zoneSequence": [1, 10],
                    "weight": 6, "tariffAttributes": ["nr_required", "tfl_lu_allowed"], "inService": true
                  }
                ],
                "transferEdges": [
                  {
                    "id": "P-lu-to-nr", "interchangeName": "Station P internal interchange",
                    "fromNode": "P-lu", "toNode": "P-nr", "directional": false,
                    "requiresTap": false, "weight": 2, "inService": true
                  }
                ],
                "osiLinks": [
                  {
                    "id": "P-Q-osi", "fromStation": "P", "toStation": "Q", "directional": true,
                    "windowSeconds": 1200, "weight": 1, "routeDemonstrationEligible": true,
                    "demonstratesStations": ["Q"], "inService": true
                  }
                ],
                "pinkReaders": [
                  {
                    "id": "P-pink", "station": "P", "demonstratesStation": "P",
                    "onTransferEdges": ["P-lu-to-nr"], "inService": true
                  }
                ],
                "routeGenerationPolicy": {
                  "defaultPathStrategy": "LOWEST_WEIGHT",
                  "alternativePathStrategy": "BOUNDED_K_SHORTEST",
                  "reasonablenessStrategy": "CONFIGURED_BOUNDS",
                  "maxAlternatives": 8,
                  "maxWeightRatioToDefault": 2.0,
                  "maxAdditionalTransfers": 3,
                  "maxOsiLinks": 2,
                  "requireObservableEvidenceForAlternativeFare": true,
                  "collapseEquivalentFareCandidates": true
                }
              },
              "fareScaleRules": [
                {
                  "id": "nr_t-current", "fareScale": "nr_t", "priority": 10,
                  "requiredAnyAttributes": ["nr_required"],
                  "requiredAllAttributes": ["tfl_lu_allowed"],
                  "permittedAttributes": ["nr_required", "tfl_lu_allowed"]
                },
                {
                  "id": "tfl_lu-current", "fareScale": "tfl_lu", "priority": 20,
                  "requiredAnyAttributes": ["tfl_lu_allowed"],
                  "requiredAllAttributes": [],
                  "permittedAttributes": ["tfl_lu_allowed"]
                }
              ],
              "fareTable": [
                {"zones": [1], "fareScale": "tfl_lu", "discount": "adult", "peakStatus": "PEAK", "amountPence": 240},
                {"zones": [1], "fareScale": "tfl_lu", "discount": "adult", "peakStatus": "OFF_PEAK", "amountPence": 200},
                {"zones": [1], "fareScale": "nr_t", "discount": "adult", "peakStatus": "PEAK", "amountPence": 260},
                {"zones": [1], "fareScale": "nr_t", "discount": "adult", "peakStatus": "OFF_PEAK", "amountPence": 210},
                {"zones": [3], "fareScale": "tfl_lu", "discount": "adult", "peakStatus": "PEAK", "amountPence": 190},
                {"zones": [3], "fareScale": "tfl_lu", "discount": "adult", "peakStatus": "OFF_PEAK", "amountPence": 150},
                {"zones": [3], "fareScale": "nr_t", "discount": "adult", "peakStatus": "PEAK", "amountPence": 210},
                {"zones": [3], "fareScale": "nr_t", "discount": "adult", "peakStatus": "OFF_PEAK", "amountPence": 170},
                {"zones": [5], "fareScale": "tfl_lu", "discount": "adult", "peakStatus": "PEAK", "amountPence": 250},
                {"zones": [5], "fareScale": "tfl_lu", "discount": "adult", "peakStatus": "OFF_PEAK", "amountPence": 210},
                {"zones": [1, 2], "fareScale": "tfl_lu", "discount": "adult", "peakStatus": "PEAK", "amountPence": 260},
                {"zones": [1, 2], "fareScale": "tfl_lu", "discount": "adult", "peakStatus": "OFF_PEAK", "amountPence": 220},
                {"zones": [1, 2, 3], "fareScale": "tfl_lu", "discount": "adult", "peakStatus": "PEAK", "amountPence": 390},
                {"zones": [1, 2, 3], "fareScale": "tfl_lu", "discount": "adult", "peakStatus": "OFF_PEAK", "amountPence": 300},
                {"zones": [1, 2, 3], "fareScale": "nr_t", "discount": "adult", "peakStatus": "PEAK", "amountPence": 450},
                {"zones": [1, 2, 3], "fareScale": "nr_t", "discount": "adult", "peakStatus": "OFF_PEAK", "amountPence": 350},
                {"zones": [1, 2, 3, 4, 5], "fareScale": "tfl_lu", "discount": "adult", "peakStatus": "PEAK", "amountPence": 700},
                {"zones": [1, 2, 3, 4, 5], "fareScale": "tfl_lu", "discount": "adult", "peakStatus": "OFF_PEAK", "amountPence": 600},
                {"zones": [1, 10], "fareScale": "nr_t", "discount": "adult", "peakStatus": "PEAK", "amountPence": 900},
                {"zones": [1, 10], "fareScale": "nr_t", "discount": "adult", "peakStatus": "OFF_PEAK", "amountPence": 800}
              ],
              "stationPairFares": [],
              "alternativeFares": [
                {"id": "A-B-via-P-pink", "origin": "A", "destination": "B", "requiredStations": ["P"], "discount": "adult", "peakStatus": "OFF_PEAK", "amountPence": 280},
                {"id": "A-B-via-Q-osi", "origin": "A", "destination": "B", "requiredStations": ["Q"], "discount": "adult", "peakStatus": "OFF_PEAK", "amountPence": 330}
              ],
              "entryCharges": [
                {"station": "A", "discount": "adult", "peakStatus": "PEAK", "chargePence": 1030, "thresholdPence": 240},
                {"station": "A", "discount": "adult", "peakStatus": "OFF_PEAK", "chargePence": 695, "thresholdPence": 200}
              ],
              "noEntryExitCharges": [
                {"station": "A", "discount": "adult", "peakStatus": "PEAK", "chargePence": 930, "thresholdPence": -200},
                {"station": "A", "discount": "adult", "peakStatus": "OFF_PEAK", "chargePence": 595, "thresholdPence": -200}
              ],
              "maximumJourneyTimePolicy": {
                "profile": "REAL_WORLD_LIKE",
                "baseChunkSeconds": 600,
                "weekdayDaytimeBaseExtraSeconds": 3600,
                "weekdayEveningSaturdayMultiplier": 1.1,
                "sundayPublicHolidayMultiplier": 1.2,
                "roundUpToSeconds": 300,
                "dualZonedStationExtraChunks": 1,
                "useHighestReasonableRouteChunkCount": true,
                "zonesOneToNineUseZonalChunks": true,
                "beyondZoneNineStrategy": "EXPLICIT_OVERRIDE_REQUIRED",
                "minimumAllowanceSeconds": 4200,
                "extraChunks": []
              },
              "maximumJourneyTimeOverrides": [],
              "capIdentities": [
                {
                  "id": "bus_tram_daily", "accountingWindow": "RAILWAY_DAY", "zonal": false,
                  "applicabilityRules": [
                    {
                      "id": "bus-tram-all-day",
                      "eligibleJourneys": [
                        {"kind": "BUS", "capZoneCondition": "ANY"},
                        {"kind": "TRAM", "capZoneCondition": "ANY"}
                      ],
                      "calendarSelectors": ["ANY"], "startRailwayTime": "04:30", "endRailwayTime": "04:30_NEXT_DAY",
                      "farePeakStatuses": ["ANY"]
                    }
                  ]
                },
                {
                  "id": "all_day", "accountingWindow": "RAILWAY_DAY", "zonal": true,
                  "applicabilityRules": [
                    {
                      "id": "all-day-anytime",
                      "eligibleJourneys": [
                        {"kind": "RAIL", "capZoneCondition": "CAP_HAS_ZONES"},
                        {"kind": "BUS", "capZoneCondition": "ANY"},
                        {"kind": "TRAM", "capZoneCondition": "ANY"}
                      ],
                      "calendarSelectors": ["ANY"], "startRailwayTime": "04:30", "endRailwayTime": "04:30_NEXT_DAY",
                      "farePeakStatuses": ["ANY"]
                    }
                  ]
                },
                {
                  "id": "weekly", "accountingWindow": "RAILWAY_WEEK", "zonal": true,
                  "applicabilityRules": [
                    {
                      "id": "weekly-anytime",
                      "eligibleJourneys": [
                        {"kind": "RAIL", "capZoneCondition": "CAP_HAS_ZONES"},
                        {"kind": "BUS", "capZoneCondition": "ANY"},
                        {"kind": "TRAM", "capZoneCondition": "ANY"}
                      ],
                      "calendarSelectors": ["ANY"], "startRailwayTime": "04:30", "endRailwayTime": "04:30_NEXT_DAY",
                      "farePeakStatuses": ["ANY"]
                    }
                  ]
                },
                {
                  "id": "off_peak", "accountingWindow": "RAILWAY_DAY", "zonal": true,
                  "applicabilityRules": [
                    {
                      "id": "off-peak-weekday-standard-rail",
                      "eligibleJourneys": [{"kind": "RAIL", "capZoneCondition": "CAP_HAS_ZONES"}],
                      "calendarSelectors": ["WEEKDAY_NON_PUBLIC_HOLIDAY"], "startRailwayTime": "09:27", "endRailwayTime": "04:30_NEXT_DAY",
                      "farePeakStatuses": ["OFF_PEAK"]
                    },
                    {
                      "id": "off-peak-weekend-holiday-rail",
                      "eligibleJourneys": [{"kind": "RAIL", "capZoneCondition": "CAP_HAS_ZONES"}],
                      "calendarSelectors": ["SATURDAY", "SUNDAY", "PUBLIC_HOLIDAY"], "startRailwayTime": "04:30", "endRailwayTime": "04:30_NEXT_DAY",
                      "farePeakStatuses": ["ANY"]
                    },
                    {
                      "id": "off-peak-bus-tram-all-day",
                      "eligibleJourneys": [
                        {"kind": "BUS", "capZoneCondition": "ANY"},
                        {"kind": "TRAM", "capZoneCondition": "ANY"}
                      ],
                      "calendarSelectors": ["ANY"], "startRailwayTime": "04:30", "endRailwayTime": "04:30_NEXT_DAY",
                      "farePeakStatuses": ["ANY"]
                    },
                    {
                      "id": "off-peak-early-origin-example",
                      "eligibleJourneys": [{"kind": "RAIL", "capZoneCondition": "CAP_HAS_ZONES"}],
                      "originStationGroups": ["early_off_peak_cap_0910"],
                      "calendarSelectors": ["WEEKDAY_NON_PUBLIC_HOLIDAY"], "startRailwayTime": "09:10", "endRailwayTime": "09:30",
                      "farePeakStatuses": ["ANY"],
                      "reason": "station-specific early off-peak cap treatment"
                    }
                  ],
                  "dateOverrides": [
                    {
                      "date": "2026-12-24",
                      "reason": "configured operator exception",
                      "applicabilityRules": [
                        {
                          "id": "off-peak-special-day-rail",
                          "eligibleJourneys": [{"kind": "RAIL", "capZoneCondition": "CAP_HAS_ZONES"}],
                          "calendarSelectors": ["ANY"], "startRailwayTime": "04:30", "endRailwayTime": "04:30_NEXT_DAY",
                          "farePeakStatuses": ["ANY"]
                        },
                        {
                          "id": "off-peak-special-day-bus-tram",
                          "eligibleJourneys": [
                            {"kind": "BUS", "capZoneCondition": "ANY"},
                            {"kind": "TRAM", "capZoneCondition": "ANY"}
                          ],
                          "calendarSelectors": ["ANY"], "startRailwayTime": "04:30", "endRailwayTime": "04:30_NEXT_DAY",
                          "farePeakStatuses": ["ANY"]
                        }
                      ]
                    }
                  ]
                }
              ],
              "capLevels": [
                {"capIdentity": "all_day", "zones": [1, 2], "discount": "adult", "amountPence": 860},
                {"capIdentity": "weekly", "zones": [1, 2], "discount": "adult", "amountPence": 4300},
                {"capIdentity": "off_peak", "zones": [1, 2], "discount": "adult", "amountPence": 590},
                {"capIdentity": "bus_tram_daily", "zones": [], "discount": "adult", "amountPence": 525}
              ],
              "busTramFares": [
                {"mode": "BUS", "discount": "adult", "amountPence": 175},
                {"mode": "TRAM", "discount": "adult", "amountPence": 175}
              ],
              "hopperWindowSeconds": 3720,
              "travelcardProducts": [
                {"id": "tc_z1_2_7d", "zones": [1, 2], "validityDays": 7, "available": true}
              ],
              "tramEligibleTravelcardZones": [3, 4, 5, 6],
              "publicHolidays": ["2026-12-25"]
            }
            """;

    private FareDataFixtures() {
    }

    public static FareDataSnapshot snapshot() {
        return snapshot(BASE_SNAPSHOT);
    }

    public static FareDataSnapshot snapshot(String json) {
        return new FareDataJsonCodec().decode(JsonParser.parseString(json).getAsJsonObject());
    }

    public static String withStationPairFare() {
        return BASE_SNAPSHOT.replace(
                "\"stationPairFares\": [],",
                "\"stationPairFares\": [\n"
                        + "    {\"id\": \"A-B-special\", \"origin\": \"A\", \"destination\": \"B\", \"discount\": \"adult\", \"peakStatus\": \"OFF_PEAK\", \"amountPence\": 290}\n"
                        + "  ],"
        );
    }

    public static String withPinkAlternativeAboveDefault() {
        return BASE_SNAPSHOT.replace("\"amountPence\": 280", "\"amountPence\": 380");
    }

    public static String withAlternativeEqualToDefault() {
        return BASE_SNAPSHOT.replace("\"amountPence\": 280", "\"amountPence\": 300");
    }

    public static String withLowerAlternativeRequiringPAndQ() {
        return BASE_SNAPSHOT.replace(
                "{\"id\": \"A-B-via-P-pink\", \"origin\": \"A\", \"destination\": \"B\", \"requiredStations\": [\"P\"], \"discount\": \"adult\", \"peakStatus\": \"OFF_PEAK\", \"amountPence\": 280},",
                "{\"id\": \"A-B-via-PQ\", \"origin\": \"A\", \"destination\": \"B\", \"requiredStations\": [\"P\", \"Q\"], \"discount\": \"adult\", \"peakStatus\": \"OFF_PEAK\", \"amountPence\": 270},"
        );
    }

    public static String withUnmatchedMultiStationAlternative() {
        return BASE_SNAPSHOT.replace(
                "{\"id\": \"A-B-via-P-pink\", \"origin\": \"A\", \"destination\": \"B\", \"requiredStations\": [\"P\"], \"discount\": \"adult\", \"peakStatus\": \"OFF_PEAK\", \"amountPence\": 280},",
                "{\"id\": \"A-B-via-PE\", \"origin\": \"A\", \"destination\": \"B\", \"requiredStations\": [\"P\", \"E\"], \"discount\": \"adult\", \"peakStatus\": \"OFF_PEAK\", \"amountPence\": 270},"
        );
    }

    public static String withMixedPinkAndOsiHigherAlternative() {
        return BASE_SNAPSHOT.replace(
                "{\"id\": \"A-B-via-P-pink\", \"origin\": \"A\", \"destination\": \"B\", \"requiredStations\": [\"P\"], \"discount\": \"adult\", \"peakStatus\": \"OFF_PEAK\", \"amountPence\": 280},",
                "{\"id\": \"A-B-via-PQ-higher\", \"origin\": \"A\", \"destination\": \"B\", \"requiredStations\": [\"P\", \"Q\"], \"discount\": \"adult\", \"peakStatus\": \"OFF_PEAK\", \"amountPence\": 360},"
        );
    }

    public static String withMjtOverride() {
        return BASE_SNAPSHOT.replace(
                "\"maximumJourneyTimeOverrides\": [],",
                "\"maximumJourneyTimeOverrides\": [\n"
                        + "    {\"origin\": \"A\", \"destination\": \"B\", \"timeCategory\": \"WEEKDAY_DAYTIME\", \"durationSeconds\": 5400, \"reason\": \"configured pair allowance\"}\n"
                        + "  ],"
        );
    }

    public static String withCompressedMjtProfile() {
        return BASE_SNAPSHOT
                .replace("\"profile\": \"REAL_WORLD_LIKE\"", "\"profile\": \"MINECRAFT_COMPRESSED\"")
                .replace("\"baseChunkSeconds\": 600", "\"baseChunkSeconds\": 60")
                .replace("\"weekdayDaytimeBaseExtraSeconds\": 3600", "\"weekdayDaytimeBaseExtraSeconds\": 300")
                .replace("\"minimumAllowanceSeconds\": 4200", "\"minimumAllowanceSeconds\": 420");
    }

    public static String withScheduleCase19AlternativeWithoutPartialMjts() {
        return BASE_SNAPSHOT
                .replace(
                        "{\"id\": \"P\", \"name\": \"Station P\", \"zones\": [2]}",
                        "{\"id\": \"C\", \"name\": \"Station C\", \"zones\": [2]},\n"
                                + "                {\"id\": \"W\", \"name\": \"Station W\", \"zones\": [2]},\n"
                                + "                {\"id\": \"P\", \"name\": \"Station P\", \"zones\": [2]}"
                )
                .replace(
                        "\"alternativeFares\": [",
                        "\"routeDescriptions\": [\n"
                                + "  {\"routeId\": \"default\", \"description\": \"Default route\", \"defaultRoute\": true},\n"
                                + "  {\"routeId\": \"via-c\", \"description\": \"Via C\", \"defaultRoute\": false}\n"
                                + "],\n"
                                + "\"fareRouteCandidates\": [\n"
                                + "  {\"id\": \"A-B-default\", \"origin\": \"A\", \"destination\": \"B\", \"routeId\": \"default\", "
                                + "\"routingType\": \"DEFAULT\", \"zones\": [1, 2, 3], \"fareScale\": \"tfl_lu\"},\n"
                                + "  {\"id\": \"A-B-via-C\", \"origin\": \"A\", \"destination\": \"B\", \"routeId\": \"via-c\", "
                                + "\"routingType\": \"ALTERNATIVE\", \"zones\": [1, 2, 3], \"fareScale\": \"tfl_lu\", "
                                + "\"enRouteStations\": [\"A\", \"C\", \"W\", \"B\"], "
                                + "\"evidenceRequirementGroups\": [{\"id\": \"via-c\", \"requirements\": ["
                                + "{\"station\": \"C\", \"methods\": [\"PINK_READER\"], \"required\": true}]}]}\n"
                                + "],\n"
                                + "\"routePricing\": ["
                                + "{\"candidateId\": \"A-B-via-C\", \"discount\": \"adult\", \"peakStatus\": \"OFF_PEAK\", "
                                + "\"pricingType\": \"FIXED_AMOUNT_OVERRIDE\", \"amountPence\": 280}],\n"
                                + "\"alternativeFares\": ["
                );
    }

    public static String withScheduleCase19AlternativeAndPartialMjts() {
        return withScheduleCase19AlternativeWithoutPartialMjts().replace(
                "\"maximumJourneyTimeOverrides\": [],",
                "\"maximumJourneyTimeOverrides\": [\n"
                        + "  {\"origin\": \"A\", \"destination\": \"C\", \"timeCategory\": \"WEEKDAY_DAYTIME\", \"durationSeconds\": 5400, \"reason\": \"case 19 evidence\"},\n"
                        + "  {\"origin\": \"A\", \"destination\": \"C\", \"timeCategory\": \"WEEKDAY_EVENING_SATURDAY\", \"durationSeconds\": 6000, \"reason\": \"case 19 evidence\"},\n"
                        + "  {\"origin\": \"A\", \"destination\": \"C\", \"timeCategory\": \"SUNDAY_PUBLIC_HOLIDAY\", \"durationSeconds\": 6600, \"reason\": \"case 19 evidence\"},\n"
                        + "  {\"origin\": \"A\", \"destination\": \"W\", \"timeCategory\": \"WEEKDAY_DAYTIME\", \"durationSeconds\": 5400, \"reason\": \"case 19 evidence\"},\n"
                        + "  {\"origin\": \"A\", \"destination\": \"W\", \"timeCategory\": \"WEEKDAY_EVENING_SATURDAY\", \"durationSeconds\": 6000, \"reason\": \"case 19 evidence\"},\n"
                        + "  {\"origin\": \"A\", \"destination\": \"W\", \"timeCategory\": \"SUNDAY_PUBLIC_HOLIDAY\", \"durationSeconds\": 6600, \"reason\": \"case 19 evidence\"}\n"
                        + "],"
        );
    }
}
