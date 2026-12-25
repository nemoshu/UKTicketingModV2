# Architecture Specification (UK Ticketing Mod)

## Explanatory Note

The Developer designated Architecture as Area 10 on 25 December 2026. All provisions of this first edition apply on transfer. The four designated Minecraft versions are 1.20.1, 1.21.1, 1.21.11 and 26.3. Modules exclusive to the private repository remain in Area 8 until release.

The numbered sections set out the requirements. Consumer notes identify the operation or check that uses a value. Explanatory notes and appendices describe the design and the evidence for it.

## Section 1 - Scope and terms

(1) This specification governs the structure common to both project repositories, the placement of new code and the addition of targets.

(1A) A target is an exact Minecraft version with its own Gradle adapter project. Sections 2 and 3 of the Infrastructure Specification govern the projects, Java versions and target entries.

> **Consumer:** `ci/check_targets.py` checks the implemented projects against `mod/settings.gradle` under section 3(6) of the Infrastructure Specification.

(2) The applicable specification for each unit governs its behaviour, data and failures. In particular, sections 2 and 3 of the Web Routes Specification govern the server and its routes and sections 2 to 5 of the Configuration Import Specification govern the import workflow.

(3) For the purposes of this specification, paths beginning with `src/` are relative to the module concerned. Other paths are relative to the repository root.

(4) The root package for the project classes in sections 2 and 3 is `uk.co.nemoshu.uk_ticketing_mod`. Names of external packages and Java platform types are independent of that root.

> **Consumer:** The direct source check under section 5 resolves the project names against this root.

(5) A direct reference includes an ordinary or static import, a qualified use and a use resolved by simple name in the same package. A name occurring only in a comment or string literal is outside this definition.

(6) The assessor is the person checking the change or the continued use of existing work.

## Section 2 - Module boundaries

(1) Each repository must contain one shared Java library in `mod/common` and one adapter in `mod/mc-<version>` for each target, where `<version>` is the exact Minecraft version.

> **Consumers:** Gradle includes the projects through `mod/settings.gradle`. The direct source check identifies the Java sources of each project.

(1A) The implementer must maintain ordinary Java sources for all targets on the same development line within each repository. The implementer must isolate game differences in the adapters and must not select production variants by preprocessing or by maintaining a branch per target.

(2) The direct source check must assign each scanned source to its Gradle project and source set. It must resolve each reference against the sources visible to that project and set.

> **Explanatory note:** A package can occur in more than one project. Sharing its name does not make another project’s classes visible.

(3) The shared library must remain independent of the game, its loader and all adapters, including through indirect dependencies.

(3A) The direct source check must reject a reference from a shared source to an adapter class or to a type in or below `net.minecraft`, `net.fabricmc`, `com.mojang` or `org.spongepowered`.

> **Consumers:** The direct source check applies the four package restrictions. The distribution inspection under section 5(1)(f) of the Infrastructure Specification checks the packaged classes for the prefixes specified there.

(3B) The assessor must examine the shared compile and runtime dependencies, public signatures, dynamic class lookup and resources for indirect access to game, loader or adapter code.

(4) The shared module must contain the game-independent uses of Gson for JSON and Jetty for HTTP. Sections 2 and 4 of the Infrastructure Specification govern the shared Java toolchain and tests.

> **Consumers:** `mod/common/build.gradle` declares the shared dependencies. The shared build and test tasks use the toolchains configured in `mod/build.gradle`.

(4A) The implementer must keep the shared library’s resources available to every adapter and place game-specific formats in the adapter that uses them. Sections 2 to 6 of the Packaging and Release Contents Specification govern the contents and locations in the distributable.

(5) Each adapter must use the shared library and must remain independent of the other adapters.

(5A) Each adapter must provide the entry points, registrations, item and block bindings, world discovery, lifecycle integration, transport, screen handlers and rendering for its own target.

(5B) Each adapter must isolate its client code so that the dedicated server can start without loading client classes.

> **Consumer:** The assessor checks server loading against the installed server result under section 6 of the Infrastructure Specification.

(6) Each target must connect its game objects to the shared services so that —

  (a) the target’s `minecraft.adapter.MinecraftCardItemAdapter` implements the shared `minecraft.adapter.CardItemAdapter` for the target’s item stack, reads an optional `core.common.CardNumber` and writes the supplied card number to a stack,

  (b) the target’s `minecraft.service.ServerTicketingServices` resolves the ticketing directory for the owning server and passes a Java `Path` to the shared `minecraft.persistence.WorldTicketingDirectory`, and

  (c) the target’s network receivers decode the target’s messages and arrange for changes to the game to run on the owning server thread.

> **Consumers:** The card operations use the adapter interface. The directory constructor takes the path. The device and ticket-machine receivers dispatch their commands to the server.

(7) The assessor must verify each target’s interface implementation, directory constructor call and dispatch of server commands. The card reference is subject to section 2(1A) of the Stored Data and Interchange Formats Specification when that specification applies.

## Section 3 - Placement and dependency directions

(1) The implementer must place each shared production class in the layer responsible for its work. The first package component below the root identifies that layer. Subject to subsection (2), a shared production class must refer only to its own layer and the layers listed for it in this table —

| Shared layer | Responsibilities | Other shared layers it may reference |
|---|---|---|
| `core` | Domain values, fares, account and ticket rules, validation and domain storage | None |
| `presentation` | Reusable text, dates and indicator presentation derived from domain values | `core` |
| `minecraft` | Game-independent ports, service helpers, persistence and display models | `core`, `presentation` |
| `web` | HTTP configuration and lifecycle, sessions, request handling, web services and templates | `core`, `presentation`, `minecraft` |

> **Consumer:** The direct source check rejects a shared production class outside these layers and any prohibited direction between them.

(2) Within shared `minecraft`, only `minecraft.service.PomJourneyHistoryProjector` may directly reference the web layer. Its permitted web types are `web.display.DisplaySurface` and `web.display.LocationDisplayNameResolver`.

> **Consumer:** The direct source check compares both ends of each reference with these two permitted pairs.

(3) An adapter production class may use shared `core`, `presentation` and `minecraft` types. Its direct references to shared `web` types must be confined to the pairs in this table —

| Adapter class | Shared web type |
|---|---|
| `minecraft.web.MinecraftWebServerLifecycle` | `web.WebTicketingServer` |
| `minecraft.service.ServerTicketingServices` | `web.service.WebTicketingServices` |
| `minecraft.service.ServerTicketingServices` | `web.display.FareDataLocationDisplayNameResolver` |
| `minecraft.service.MinecraftPomService` | `web.display.LocationDisplayNameResolver` |
| `minecraft.network.DeviceConfigurationPayloads` | `web.service.AdminPublishedFareDataReferences` |

> **Consumer:** The direct source check applies the same five pairs separately to each target.

(4) The direct source check must match each exception by the source module and the full names of the referring and referred classes. A production source must not use a project package wildcard across a layer or module boundary.

(4A) The assessor must check that access through an intermediate type, public signature or dynamic lookup does not move a responsibility outside the layer assigned by subsection (1).

(5) For new work the implementer must separate the common rule from the game operation it needs. The implementer must put the rule in the responsible shared layer, pass game-independent values across the boundary and implement the game operation in the adapter. The implementer must not duplicate fare or presentation rules across targets.

(5A) The implementer must reuse a suitable existing adapter interface. The implementer may introduce a new shared adapter interface only if at least two targets need different implementations of the same operation.

> **Permitted choice:** The implementer may choose the internal classes of a layer or adapter subject to this section, the module boundaries in section 2 and the applicable unit contracts.

## Section 4 - Tests and fixtures

(1) The implementer must place a test according to the dependencies needed to compile it and exercise its subject. A test requiring the game, loader or a target implementation, or checking a target package or resource, must be in that target’s `src/test`. No test may depend on another adapter.

(1A) The implementer must place shared tests in the common module’s `src/test` and reusable shared test helpers in its `src/testFixtures`. Both sets must run on Java 17 without the game, loader or adapters.

> **Consumers:** The direct source check resolves test references by source set. The common test task exercises the shared code. Sections 4(14) and 4(15) of the Infrastructure Specification govern test identities when tests move.

(2) The production layer directions and exceptions in section 3 apply to production code. A test may exercise several layers.

(2A) The implementer must arrange the dependencies of the source sets so that —

  (a) production code depends on neither tests nor fixtures,

  (b) shared fixtures have no dependencies within the project other than shared production code and other shared fixtures, and

  (c) target tests have access to shared fixtures without depending on the shared test suite.

> **Consumers:** The direct source check verifies visibility between sets. The assessor inspects the Gradle dependencies and the distribution result under section 5(1)(g) of the Infrastructure Specification.

(2B) The implementer must place a reusable test double in the shared fixtures if it serves several suites and meets subsection (1A). A double that needs a target must stay with that target’s tests.

(2C) Where a project contains dedicated test-player sources, the direct source check must report them separately and exclude their internals from its placement checks. The Test Tools Specification governs those tools.

(3) The direct source check must distinguish `src/main`, `src/test` and `src/testFixtures` by module and report each excluded source set. The assessor must account for each exclusion before relying on the result.

(4) Each adapter must keep its test clock agent in `src/roundCClock` and its packaging helper in `src/roundCClockPackaging`. The helper must serve only to prepare the separate agent.

(4A) Among the scanned source sets, only the same adapter’s `src/test` may use its agent output. The implementer must place the loader probes there. No scanned set may use the packaging helper.

(4B) The implementer must keep both outputs out of production dependencies, distributables and native runs.

> **Consumers:** The assessor examines each adapter’s Gradle dependencies and relocation task, the distribution inspection and the recorded classpath of the run.

(5) The direct source check must report the two sets in subsection (4) separately and exclude their internals from the ordinary scan. It must check incoming references to `uk.co.nemoshu.uktm_round_c_clock` and `uk.co.nemoshu.uktm_round_c_packaging` against subsection (4A). Of the scanned sources, only an adapter test may declare a class in either package.

> **Consumer:** The direct source check uses the two reserved package names to identify declarations and references.

## Section 5 - Changes and new targets

(1) The assessor must identify the projects, source sets and dependency directions affected by each change. For a shared change the assessor must recheck every consuming target under sections 2 to 4.

(2) The direct source check must identify the sources it examined and each offending source and dependency. It must report an incomplete check if —

  (a) a required project is missing, an implemented adapter is outside the scan or a required production set is empty,

  (b) a required source set cannot be identified, or

  (c) a required input cannot be read or decoded.

> **Consumer:** `ci/check_architecture.py` compares its coverage with the implemented set in `ci/targets.json`. The check under section 3(6) of the Infrastructure Specification compares that set with the Gradle settings.

(2A) The assessor must withhold a passing result until the cause of any failure or incomplete check has been corrected and the affected checks have passed.

(2B) The tests of the direct source check must demonstrate detection of a permitted reference and rejection of a forbidden one.

(2C) The assessor must reconcile the reported scope with the build and record the revision and results of checks performed outside CI. The Infrastructure Specification governs execution in CI.

(3) Before adding a target the Secretary of Programming must identify the exact Minecraft version and obtain any necessary change to the designation or applicable specifications.

(3A) The implementer must assess the proposed adapter’s mappings, loader and API compatibility, resources, registrations and distribution descriptor. Sections 2 and 3 of the Infrastructure Specification govern the build inputs, packaging task and initial runtime setting.

(4) The implementer must add the adapter to the direct source check when entering its project in the implemented set. The project must remain outside that set until the adapter exists.

(4A) The assessor must verify both ends of the network contract using a client and server for the same target. The assessor must check that each end can read the other’s messages and that malformed messages are rejected.

(4B) For a change affecting released data, the assessor must apply section 3(5) of the Technical Specifications Act and the applicable storage and interchange requirements.

(5) Before claiming support for a new target the Secretary of Programming must obtain the Architecture Secretary’s independent assessment and disposition of the findings. A person other than the contributor must merge the reviewed implementation before that claim. The contributor must not approve it. A support finding applies only to the exact target assessed.

(6) Before recommending support the assessor must link the structural assessment to the production revision and artifact digests covered by the required build and installed evidence and any applicable release evidence. The assessor must identify outstanding checks and the scope of each decision allowing reliance on earlier evidence.

> **Explanatory note:** Infrastructure sections 4 to 7 and 9 and Packaging and Release Contents sections 2 to 8 govern the corresponding checks. The requirements for each operation govern the user-facing cases. An unperformed check supplies no evidence of a pass.

(7) Existing work must conform by the time this edition takes effect. The Secretary of Programming must complete the assessment by that time. This edition permits no temporary departure.

## Appendix 1 - Existing work

The existing division into a shared project and four target projects continues. This edition changes no stored data or reader. The existing rules for using data from `v0.1.0-alpha.1` continue to apply. The packages `minecraft.adapter`, `minecraft.block`, `minecraft.block.entity`, `minecraft.client`, `minecraft.screen` and `minecraft.service` occur in both shared and target code. For example, the target test `PomZoneRangeFormatterTest` uses the adapter’s `MinecraftPomService` by simple name. The test belongs with that target.

## Appendix 2 - Assessment status

At public revision `0e290b7608dd389e7a4b3b270665c30709d8dbcf` the source review identified one shared projector and four adapter classes per target with the direct web references in section 3. It located each card adapter, directory constructor and device and ticket-machine dispatch, and checked the build declarations for the shared library and the separate clock outputs. Those observations do not establish that the complete runtime dependency graph conforms. The direct source check was a prototype at that revision. Its tests are separate from verification of the version in the repositories. The earlier tests alone do not establish conformity at transfer.

## Appendix 3 - Source map

| Sections | Sources for assessment |
|---|---|
| 1, 2 and 5 | `mod/settings.gradle`, `mod/build.gradle`, `mod/common/build.gradle`, the adapter build files, `ci/targets.json` and `ci/check_targets.py` |
| 1 to 5 | Direct source check in `ci/check_architecture.py` and the assessor’s comparison of its coverage with the build |
| 2 and 3 | Production Java in `mod/common/src/main/java` and each adapter’s `src/main/java`, including the named classes in sections 2 and 3 |
| 4 | Shared and target test sources, shared test fixtures, adapter build files, `ci/test_identities.py` and `ci/baselines/test-identities.txt` |
| 5 | `ci/inspect_distribution.py`, `ci/smoke_server.py`, `ci/runtime_probe.py` and the applicable release records |
