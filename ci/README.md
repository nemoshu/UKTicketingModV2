# Build matrix CI (Plan 018 slice 18.3)

Owned by the Infrastructure Secretary. The workflow is `.github/workflows/build-matrix.yml`. It runs on pull requests to `main`, on pushes to `main`, and on manual dispatch. The existing manual synchronization workflow is unchanged.

**Transient download failures.** Both Gradle steps run through `ci/gradle_retry.sh`, which retries up to three times, with back-off, only for a dependency-download failure. The log must show Gradle's resolution failure (`Could not GET`, `HEAD`, `download` or `resolve`), a transient network marker (HTTP 429, a timeout or a connection reset), and no failing test. Any other failure, including a test that prints a network error, fails at once.

**CI budget (#341).** The account has a fixed 3,000 Actions minutes a month, and a full matrix run costs about 15 billed minutes.
- Draft pull requests don't run. They run when marked ready for review, or by manual dispatch for an earlier check.
- Pull requests and pushes whose changed files are all in `working/**` (except `working/device-geometry-308/**`, which `ValidationSoundResourcesTest` reads), `implementation-plans/**`, release data (`release/**`, read only by `release.yml` at tag time) or other Markdown (`**/*.md`; except root `COPYRIGHT-SCOPE.md`, which is packaged in binary and source jars and is re-included after both exclusions). The packaged manual is the HTML in `user-manual/site`, which still triggers. These excluded-only changes don't trigger a run. On a pull request, GitHub filters against the PR's whole diff, so an evidence commit on a PR that also changes code still runs.

- On a push to `main`, `ci/already_verified.py` runs in the contract job. If the pushed tree is byte-identical to the head of the merged pull request, and that head already passed a run in which every job succeeded, only the contract job runs. Any doubt or API error means a full run.

No branch requires these checks, so a skipped run blocks nothing. Any new target or cell should state its cost per run, and the InS keeps a monthly usage tally.

## Contract

`targets.json` lists the targets in two groups:

- **`implemented`:** each implemented adapter, with its Java version, distribution path, expected nested jars, registry expectations and pinned server inputs.
- **`planned`:** targets whose adapter does not exist yet. They have **no** CI cell and are never shown as passing. A planned target moves to `implemented` in the same reviewed PR that adds its adapter project.

`check_targets.py` fails when either of these is true:

- `mod/settings.gradle` and `implemented` disagree;
- a target's `expected/<project>-registry.txt` differs from the blocks, items and block-entity types registered in that adapter's sources.

## Architecture check

`check_architecture.py` is the direct source check of the Architecture Specification. The contract job runs `python3 ci/check_architecture.py mod` on every run, after `check_targets.py`. It takes under a second.

- **Scope.** It scans `mod/common` (`main`, `test`, `testFixtures`) and each adapter listed under `implemented` in `targets.json` (`main`, `test`). It reports the clock-agent sets, `testPlayer` sets and any `mc-*` directory not yet implemented, but doesn't scan them.
- **Exit status.** 0 is a pass, 1 a violation and 2 an incomplete check. Either failure fails the job. An incomplete check means an implemented adapter is missing, a scanned set is too small, or the target list, a source or a directory can't be read or decoded.
- **Tests.** `test_check_architecture.py` runs 75 cases (accepted and rejected references, and the incomplete-check controls) on copies of `mod/`. It takes about a minute, so `.github/workflows/architecture-check.yml` runs it only on pull requests that change the check, its tests or that workflow, and on manual dispatch. Run it locally with `python3 ci/test_check_architecture.py mod <empty work directory>`.

## Per-target packaging

The prepared alpha version is `0.1.0-alpha.1`. Every target, including 1.20.1,
uses `uk-ticketing-mod-mc-<exact-version>-0.1.0-alpha.1.jar`; its nested own common
jar is `uk-ticketing-common-0.1.0-alpha.1.jar`. `targets.json` names those exact
artifacts. Dependency pins, enabled installed gates and identity expectations
are unchanged. This naming does not determine which targets pass client acceptance
or authorize a tag/publication.

Each implemented target names its `package_task`. It is `remapJar` for the obfuscated targets built with the remapping Loom plugin, and `jar` for 26.3, built with the non-remapping `net.fabricmc.fabric-loom`. The adapter cell runs `:<project>:check :<project>:<package_task>`.

## Game rules

Registry expectations list each registered game rule as `game_rule <full /gamerule name> <default> <min> <max>`. `check_targets.py` reads these from `ModGameRules`, and fails if any registration cannot be parsed. The installed smoke checks that `/gamerule <name>` reports the default. The name differs by target: `ukTicketingGateOpenTimeoutTicks` on 1.20.1 and 1.21.1, `uk-ticketing-mod:gate_open_timeout_ticks` on 26.3.

## Per-target installed-runtime gate

Each implemented target has `installed_runtime`. The installed smoke and runtime-probe boots run only when it is `enabled`. A newly implemented target is committed `disabled-pending-review` and enabled after AS disposition. Its build, tests, test identities, distribution inspection and static probe checks run from the start.

## Java versions

- **`gradle_host_java`** (top level of `targets.json`) is the JVM that runs Gradle itself. `check_targets.py` fails if it differs from the host guard in `mod/build.gradle`.
- **Java 17** is installed in every adapter cell and handed to Gradle, because `:common` always compiles for Java 17.
- **Each target's `java`** is the game JVM. It is used for that target's compilers and tests (Gradle toolchains, handed to Gradle by path because toolchain auto-download is disabled) and for the installed server smoke (`JAVA_HOME`). The smoke refuses to run on any other Java.

## Jobs

1. **CI contract:** `check_targets.py`.
2. **Shared module:** `:common:check` with Java 17 toolchains, once per run.
3. **One cell per implemented target:**
   - `:<project>:check :<project>:remapJar` on the target's Java;
   - `inspect_distribution.py`;
   - `smoke_server.py`;
   - the fixtures, when the contract job's gate allows them (below).
4. **Test identities:**
   - collects every executed `project:class#name` from the common and adapter results;
   - fails if any identity in `baselines/test-identities.txt` is missing, failed or skipped;
   - allows additions.

   A test that is deliberately removed must be removed from the baseline in the same reviewed PR.

## Distribution inspection (`inspect_distribution.py`)

The inspector checks the final remapped jar:

- the minimum Fabric Loader and Fabric API versions in `fabric.mod.json` are those of the installed checks, read from `launcher_url` and `fabric_api_url` in `targets.json`;
- the third-party notices, `META-INF/UKTM-THIRD-PARTY.txt` in the outer jar and `META-INF/uktm-third-party/` in the common jar, are exactly the source files, once each and byte for byte;
- `fabric.mod.json` id, version, `minecraft` and `java` dependencies, and that both entry-point classes are present;
- the expected nested jars, the common jar included, each exactly once;
- no class duplicated across the outer and nested jars (`module-info.class` excepted);
- no `net/minecraft`, `net/fabricmc` or `com/mojang` references in common;
- no test-clock, testing, fixture or evidence content anywhere;
- the manual packaged in common byte-identical to `user-manual/site`, and not duplicated in the outer jar.

## Installed dedicated-server smoke (`smoke_server.py`)

The smoke runs the built jar on a clean, non-development Fabric dedicated server with only the pinned Fabric API beside it. The launcher is pinned by SHA-256 and Fabric API by SHA-512. The world is a disposable flat one, bound to loopback, with no operator grant and no client.

**Boot 1** checks:
- that the mod loads, the nested common jar resolves, and the web server listens on `127.0.0.1:8765`;
- that `/` and `/admin/login` return 200;
- that the three manual pages return 200 and are byte-identical to `user-manual/site`, and that `/manual/manifest.sha256` returns 404;
- that the server's listeners are loopback only;
- every expected block (`setblock`), item (`clear` parsing) and block-entity registration;
- that mod data is written: a configured validator, a machine block, and a disposable web admin;
- save, then stop, then Java exit 0.

**Boot 2** reloads the same world and checks:
- that the device configuration and machine persist;
- that the admin store reloads: the correct password gets a 303 redirect, and a wrong one gets 401;
- save, then stop, then Java exit 0.

**Failure conditions:** the smoke fails on any crash report. It also fails if the random admin password ever appears in a log. That password is never printed or written by the script.

**Output:** `report.json` and the two server logs are uploaded as evidence. The world is not uploaded.

**Local run:**
```sh
JAVA_HOME=<JDK 17> python3 ci/smoke_server.py . mc-1.20.1 <fresh dir> [<cache dir>]
```

**Negative controls only:** the `UKTM_DISTRIBUTION` environment variable substitutes another jar. CI never sets it.

## Installed runtime Gson origin and corpus replay (`runtime_probe.py`)

This answers Plan 018 §3.1. A third installed boot uses the same pinned server inputs as the smoke, on the target game Java, plus a CI-only probe mod (`runtime-probe/`). The probe is compiled here with `javac --release 17` against the common and Gson jars **taken from the built distributable**. A compile-only stub stands in for Fabric's `ModInitializer` and is never packaged. The probe jar exists only in the work directory.

Inside Knot the probe records three things:
- **Gson origin.** The `com.google.gson.Gson` class that production `TicketingGson` resolves, with its loader, code source and `Gson.class` bytes hash. That hash is matched against every jar on the server's disk, nested jars included. The JVM's `-Xlog:class+load` record must show exactly one `Gson` definition, from the same source.
- **Corpus replay.** The fixed corpus in `corpus/storage-golden/` is replayed through the production codecs. It holds the eight `golden/` files of the #317 storage-corpus packet (`working/minecraft-compatibility-316/18.0-storage-corpus`, last changed in commit `bb85293a`). The files are byte-identical copies, and `corpus/storage-golden.sha256` holds their original hashes, checked before use. Every output must be byte-identical to its input.
- **Schema check.** A schema-999 copy of the rich card must be rejected without being rewritten.

**Review gate:** the probe **boot** runs only when `targets.json` `runtime_probe_boot` is exactly `enabled`. It is committed as `disabled-pending-review` and enabled only after AS review/disposition. Until then, CI runs `runtime_probe.py --static-only`: the corpus hash check and the probe compile/package against the built distributable, with no server started.

**Gson selection:** which Gson the game selects is **recorded**, not asserted. The run fails only on:
- an ambiguous or unreadable origin;
- disagreement between the probe and the class-load log;
- any corpus change;
- a crash.

**Replay logic:** the probe's replay is the retained `05-replay` `StorageCorpusProbe` replay path, with generate mode and the testing-fixture imports removed. The corpus does not cover gateline linkages or the admin and web stores. Fixtures hold no credentials.

## Fixtures in the matrix (`fixture_gate.py`)

`ci/targets.json` may list `fixtures`. Each entry has a `name`, a `script`, the `part` to run, the `gradle_task` that builds what the script needs, and the `paths` (globs; `**` crosses directories) whose change starts it. The contract job's gate prints `fixtures=true` only for:

- a pull request that changes a listed path, the script, `ci/targets.json`, `fixture_gate.py` or the workflow, while this repository's billed minutes for the calendar month (UTC, each job rounded up to a whole minute, all workflows) are at most 2,500;
- a manual run with `run_fixtures` set.

Pushes and release calls never run them. Above the ceiling, or when the minutes cannot be counted, or on any other error, the gate prints `fixtures=false` and gives the reason in the step summary. Each cell with an enabled installed runtime then builds each `gradle_task` and runs `python3 SCRIPT . PROJECT WORKDIR CACHE PART`. Its `report.json` and server boot logs are kept, but not the world.

Cost: a fixture adds its own running time to each cell. The pull request that lists a fixture states the billed minutes it adds (Infrastructure Specification 10(1)).

## Not covered

- client or installed-client classloading;
- native in-game behaviour;
- authenticated customer flows;
- MTR worlds.

These remain Plan 018 §7 native and per-target gates. MTR is not a gate.

## Manual synchronization (Plan 019 19.5)

`.github/workflows/manual-synchronization.yml` runs `ci/check_manual.py` and then the manual's own tests. It runs on the branch or pull request under test, when the manual, the web templates or the web servlet change.
- **Freshness:** a scratch rebuild reproduces the committed `user-manual/site/index.html` and `manifest.sha256`.
- **Manifest:** the manifest matches the committed site files.
- **Links:** every `manual/#anchor` in the templates and servlet exists in the manual.

The check must run before the tests, because the tests rebuild the site in place. The former cross-branch main/implementation comparison has been retired. Agreement between the branches comes from the reviewed production-to-main reconciliation, and the packaged copy is checked by the build matrix.

## Release workflow (Plan 019 19.5)

`.github/workflows/release.yml` runs only when a version tag `v<mod_version>` is pushed.
1. **Preflight.** The tagged commit must be on `main`, and the tag must equal `v` plus `mod_version`. `release/<version>/` must contain `RELEASE-NOTES.md`, `shipped-targets.json` and `accepted-candidates.json`. That last file maps each shipped target to the SHA-256 of the exact jar accepted on an installed client. That file lists only implemented targets, and is written once installed-client acceptance has decided what ships. **Nothing ships by default.**
2. **Build.** It calls `build-matrix.yml` as a reusable workflow with `upload_distributions: true`. The full matrix and every gate run; the post-merge de-duplication is limited to branch pushes, so a tag is never skipped. Each cell uploads its exact `distribution` jar only if all its gates pass.
3. **Draft release.** `ci/release_prepare.py assemble` copies exactly the shipped targets' jars named in `targets.json`, so `-sources` and test-clock jars never ship. It refuses any built jar whose SHA-256 differs from its accepted candidate (AS release condition, 6975471791), because the shipped jar must be the client-accepted jar. A difference needs an entry-level comparison and an explicit re-acceptance decision. It adds the pinned example asset from `example-bundle-source.json` only if its size and SHA-256 match, and writes `SHA256SUMS`. `gh release create --draft` then attaches them, using the release notes as the body.

**CI never publishes the draft and never changes repository visibility.** Both are the developer's decisions. The cost is about one full matrix run per tag (#341).
