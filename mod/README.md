# Module Build

Run commands from `mod/` with `JAVA_HOME` set to a Java 25 JDK (the laid host is Temurin 25.0.5+8). The checked-in wrapper pins Gradle 9.6.0 with its distribution SHA256; both Loom plugin families are pinned to 1.17.21. Install separate Java 17 and Java 21 JDKs for the older target toolchains. Automatic toolchain downloads are disabled; installations outside standard discovery locations can be listed in the user's Gradle properties with `org.gradle.java.installations.paths`.

The Gradle host is not the game runtime. `:common` and `:mc-1.20.1` compile with `--release 17` and use Java 17 for their tests and JavaExec tasks. The merged `:mc-1.21.1` adapter uses Java 21, Minecraft 1.21.1, Loader 0.20.1 and Fabric API 0.116.17+1.21.1. The new candidate `:mc-1.21.11` uses Java 21, exact Minecraft 1.21.11, Loader 0.20.1, Fabric API 0.141.6+1.21.11, Mojang mappings and remapped jars. The merged `:mc-26.3` uses Java 25, exact Minecraft 26.3, Loader 0.20.1 and Fabric API 0.165.2+26.3, with the unobfuscated Loom plugin and ordinary jar packaging (no mappings/remap task). All consume the same Java 17 common artifact. Build success is not installed/native acceptance or a support claim. Installed-distribution/jar-in-jar CLIENT acceptance remains a section 7 /18.V limitation for the earlier ports; 1.21.11 has no installed or native acceptance yet.

```sh
./gradlew clean build roundCClockAgent
./gradlew check
./gradlew :common:test --tests '*MoneyTest'
./gradlew :mc-1.20.1:test --tests '*DeviceGeometryTest'
./gradlew :mc-1.20.1:build
./gradlew :mc-1.21.1:build
./gradlew :mc-1.21.11:build
./gradlew :mc-26.3:build
```

Root `test` aggregates common and all present adapter suites; filtered tests require the qualified module task above. Root `testClasses` and `sourcesJar` forward to all modules. Root `remapJar` retains its distribution aggregation meaning, selecting remapped jars for older targets and the ordinary 26.3 jar. Artifacts are `build/libs/uk-ticketing-mod-mc-1.20.1-0.1.0-alpha.1.jar`, `build/libs/uk-ticketing-mod-mc-1.21.1-0.1.0-alpha.1.jar`, `build/libs/uk-ticketing-mod-mc-1.21.11-0.1.0-alpha.1.jar` and `build/libs/uk-ticketing-mod-mc-26.3-0.1.0-alpha.1.jar`. Install only the artifact for the exact target, never multiple targets together. Each includes one common jar and eight runtime library jars. As laid in Plan 018 section 3.5, only the new 1.21.11 adapter declares/nests Gson 2.13.2; common and existing adapter declarations remain unchanged. Actual game selection must be verified separately. Common and target sources jars are separate. Root `roundCClockAgent` retains its baseline Java 17 meaning; target-qualified variants use the target Java. The 26.3 test/clock-packaging ASM pin is 9.11.1 under the laid tooling addendum; the Java 21 adapters use the existing 9.7.1 pin. Neither test fixtures nor clock agents are production dependencies or authorized for native runs.

`:common` is a plain Java 17 library with no Minecraft/Fabric classpath. It owns the core, shared presentation/storage/web code and web/manual resources. The baseline adapter owns game code, game assets and Fabric metadata. Shared test helpers and example-data resources are supplied through the test-fixtures variant, not copied into the production artifact.

The four fixture commands retain their root names and properties:

```sh
./gradlew runAudienceTaskFixture -PfixtureMode=seed -PfixtureWorld=/absolute/new/world
./gradlew runAudienceHistoryFixture -PfixtureMode=seed -PfixtureWorld=/absolute/new/world
./gradlew runRoundCFixture -ProundCFixtureMode=export -PfixtureWorld=/absolute/test/world
./gradlew runInGameTaskFixture -PfixtureMode=seed -PfixtureTask=8 -PfixtureRoot=/absolute/new/fixture
```

Fixture creation is not a game run. Existing fixture semantics, refusal rules and output ownership still apply. Allocate and record fresh literal paths for an authorized run; do not use these illustrative paths directly.

Game tasks are target-qualified. Their configuration requires Java 17; actual launch/runtime acceptance must be witnessed separately:

```sh
./gradlew :mc-1.20.1:runServer -PfixtureServerDir=/absolute/new/server
./gradlew :mc-1.20.1:runClient -PfixtureClientDir=/absolute/new/client-work '--args=--gameDir /absolute/new/profile --width 640 --height 480'
```

Follow the repository native-client skill and current review, operator, time-window and privacy requirements before launching. The client working/log directory and game directory are distinct recorded paths. No installed/native success or new-version support is inferred from a build or dry-run task graph.

Modern target-qualified game tasks require Java 21 for 1.21.1/1.21.11 and Java 25 for 26.3, with the same separate authorization and evidence gates. No new game run is authorized by these build instructions. Fresh synthetic modern fixtures are required: `uk-ticketing-mod:card_number` stores only a card reference, never balance or account data. The historical Task 8 datapack uses a 1.20.1 format and must not be reused as a working modern fixture without a separately reviewed format update. Existing world/item NBT conversion is not promised. The server's common repositories remain authoritative for missing or unknown references. The 1.21.11/26.3 registered timeout rule is `uk-ticketing-mod:gate_open_timeout_ticks`, preserving default 400 and bounds 100..1200; no old-world rule-name migration is promised.

| Target | `/gamerule` Name | Default | Allowed Range |
|---|---|---|---|
| 1.20.1 / Java 17 | `ukTicketingGateOpenTimeoutTicks` | 400 ticks | 100..1200 ticks |
| 1.21.1 / Java 21 | `ukTicketingGateOpenTimeoutTicks` | 400 ticks | 100..1200 ticks |
| Candidate 1.21.11 / Java 21 | `uk-ticketing-mod:gate_open_timeout_ticks` | 400 ticks | 100..1200 ticks |
| 26.3 / Java 25 | `uk-ticketing-mod:gate_open_timeout_ticks` | 400 ticks | 100..1200 ticks |
