# Infrastructure Specification (UK Ticketing Mod)

## Explanatory Note

**Area:** area 1 of the [specification programme](https://github.com/nemoshu/secretariat/blob/main/programmes/uk-ticketing-mod.md), designated by the developer on 15 December 2026: version targets, build and CI checks, manual build and synchronisation, and the release workflow. **Edition:** fourth edition. It inserts sections 4(9A) to (9C), which run the direct source check of the Architecture Specification and its tests in CI. The third edition inserted the definitions of "fixture" and "trigger path" in section 1(1), section 3(3A), section 4(9)(c)(vi) and sections 4(18) to (22), and changed sections 4(2)(c) and (d), 4(9)(c)(iv) and (v), and 4(17). The second edition changed section 9(5) and inserted sections 1(3) and 9(5A). **Made by:** the Secretary of Programming, acting as the Infrastructure Secretary. **Verified against:** `main` at `bf83896c1454d246ccdecb20c722d044612dccf4`, and the corresponding `implementation` branch; for the provisions this edition inserts or changes, the change that makes them (Appendix 2).

This specification states how the mod is built, checked and released, and the contracts between the files that do so. It does not specify the behaviour of the mod, which the Act and Orders specify. The contents of the distributed files are area 9. The content of the user manual is area 7.

Text in square brackets marked "Explanatory Note" explains and does not bind. A line beginning "Consumer:" names the code or check that uses or enforces the value before it, as section 3(4) of the Technical Specifications Act requires.

## Section 1 - Interpretation and application

(1) In this specification —

  "**accepted candidate**", for a target and a version, means the exact jar accepted on an installed client for that target under section 9(5);

  "**cell**" means the job of the build matrix that builds and checks one target;

  "**fixture**" means an entry under `fixtures` in the targets file;

  "**production branch**" means `main`, or, in a repository of the project whose production work is kept on `implementation`, `implementation`;

  "**target**" means a Minecraft version for which an adapter project is built;

  "**targets file**" means `ci/targets.json`;

  "**trigger path**", of a fixture, means a path that matches one of the fixture's `paths` or is its `script`, the targets file, `ci/fixture_gate.py` or `.github/workflows/build-matrix.yml`.

(2) This specification applies to every repository of the project. A path in this specification is relative to the root of the repository concerned.

(3) Section 9(5A), and the opening words of section 9(5) so far as they refer to it, take effect when area 9 of the specification programme transfers.

## Section 2 - Version targets

(1) The mod must be built for the following targets, with the game Java and packaging task shown —

| Project | Minecraft | Game Java | Packaging task |
|---|---|---|---|
| `mc-1.20.1` | 1.20.1 | 17 | `remapJar` |
| `mc-1.21.1` | 1.21.1 | 21 | `remapJar` |
| `mc-1.21.11` | 1.21.11 | 21 | `remapJar` |
| `mc-26.3` | 26.3 | 25 | `jar` |

  Consumers: `mod/settings.gradle`; the targets file; `ci/check_targets.py`.

  [Explanatory Note: section 1(6) of the UK Ticketing Mod Act leaves the range of versions to the Secretary of Programming. The developer settled it on #316: 1.20.1, 1.21.1, the final 1.21.x release and 26.x. MTR is not a dependency and is not a test gate.]

(2) The shared module `common` must compile for Java 17. Consumer: the `subprojects` block of `mod/build.gradle`.

(3) Gradle must run on Java 25. Consumers: the host guard in `mod/build.gradle`, which fails on any other Java; `gradle_host_java` in the targets file.

## Section 3 - The targets file

(1) The targets file must list each target of section 2(1) under `implemented`. A target whose adapter project does not yet exist may be listed under `planned`.

(2) Each entry under `implemented` must state —

  (a) `project`, the Gradle project name;

  (b) `minecraft`, the exact Minecraft version;

  (c) `minecraft_dependency`, the value required of the `minecraft` dependency in the packaged `fabric.mod.json`. Consumer: `ci/inspect_distribution.py`;

  (d) `java`, the game Java major version;

  (e) `package_task`, being `remapJar` or `jar`. Consumer: the packaging step of the cell;

  (f) `installed_runtime`, being `enabled` or `disabled-pending-review`. Consumer: the gates of the cell under section 4(9)(c)(iii) and (v);

  (g) `distribution`, the path of the distributable jar. Consumers: `ci/inspect_distribution.py`; the upload step of the cell; `ci/release_prepare.py`;

  (h) `nested_jars`, the exact file names of the jars nested in the distributable. Consumer: `ci/inspect_distribution.py`;

  (i) `registry`, the path of the file of expected registrations. Consumer: `ci/check_targets.py`; and

  (j) `server`, the URL of the Fabric server launcher with its SHA-256 and the URL of Fabric API with its SHA-512. Consumers: `ci/smoke_server.py`; `ci/runtime_probe.py`.

(3) The top level of the targets file must state —

  (a) `gradle_host_java`, being `25`; and

  (b) `runtime_probe_boot`, being `enabled` or `disabled-pending-review`. Consumer: the gate of the cell under section 4(9)(c)(v).

(3A) The top level of the targets file may list `fixtures`. Each fixture must state —

  (a) `name`, which names its working directory and its kept reports;

  (b) `script`, the path of the script that runs it;

  (c) `part`, the argument that selects what the script runs;

  (d) `gradle_task`, the task of each adapter project that builds what the script needs beyond the distributable; and

  (e) `paths`, a list of globs, in which `**` matches any sequence of characters including `/`, and `*` and `?` match within one path segment.

  Consumers: `ci/fixture_gate.py`; the fixture steps of the cell.

(4) A target newly listed under `implemented` must be listed with `installed_runtime` set to `disabled-pending-review`. The value may be changed to `enabled` only after that target's installed runtime has been reviewed and accepted.

(5) A target listed under `planned` must not have a cell.

(6) The contract check, `ci/check_targets.py`, must fail where —

  (a) an adapter project included by `mod/settings.gradle` is not listed under `implemented`;

  (b) a project listed under `implemented` is not included by `mod/settings.gradle`;

  (c) a project is listed both under `implemented` and under `planned`;

  (d) `gradle_host_java` differs from the Java version in the host guard of `mod/build.gradle`, or the guard is absent;

  (e) a value under subsection (2)(e) or (f) is not one of those permitted; or

  (f) the blocks, items, block-entity types, data component types or game rules registered by an adapter's sources differ from its file of expected registrations, or a game-rule registration cannot be read.

(7) A game rule must be listed in the file of expected registrations with its full name, default, minimum and maximum.

## Section 4 - Build matrix

(1) The build matrix is `.github/workflows/build-matrix.yml`.

(2) The build matrix must run on —

  (a) a pull request to the production branch, when opened, synchronised, reopened or marked ready for review;

  (b) a push to the production branch;

  (c) manual dispatch, with inputs `upload_distributions` and `run_fixtures`, each defaulting to false; and

  (d) a call from the release workflow, with the input `upload_distributions`.

(3) A pull request or push under subsection (2)(a) or (b) must not start a run where every changed path is —

  (a) under `working/`, other than under `working/device-geometry-308/`;

  (b) under `implementation-plans/`;

  (c) a Markdown file, other than `COPYRIGHT-SCOPE.md` at the root; or

  (d) under `release/`.

(4) A path read by a build, a test or a check of the build matrix must not be excluded under subsection (3).

  [Explanatory Note: `ValidationSoundResourcesTest` reads `working/device-geometry-308/`, and `COPYRIGHT-SCOPE.md` is packaged into every jar. They are excepted for that reason.]

(5) A draft pull request must not run the build matrix. Consumer: the condition on the contract job, on which every other job depends.

(6) Subsection (7) applies where —

  (a) the run is for a push to a branch;

  (b) the pushed commit is associated with a merged pull request whose head commit has the same tree; and

  (c) a pull-request run of the build matrix on that head concluded successfully, with every job run and successful.

(7) Where subsection (6) applies, the run must skip every job except the contract job. Consumer: `ci/already_verified.py`, which reports whether subsection (6) applies.

(8) A run must not skip any job under subsection (7) where `ci/already_verified.py` cannot establish that subsection (6) applies, including on any error, or where the run is called by the release workflow.

(9) A run must perform, in order —

  (a) the contract check under section 3(6);

  (b) once, `:common:check`; and

  (c) in one cell for each target listed under `implemented` —

    (i) `check` and the target's packaging task;

    (ii) the distribution inspection under section 5;

    (iii) the installed server smoke under section 6, where the target's `installed_runtime` is `enabled`;

    (iv) the static checks of the runtime probe under section 7(1);

    (v) the installed runtime probe under section 7(2), where both `runtime_probe_boot` and the target's `installed_runtime` are `enabled`; and

    (vi) each fixture, where section 4(18) applies; and

  (d) the comparison of test identities under subsection (14).

(9A) The contract job must run the direct source check required by the Architecture Specification, `ci/check_architecture.py`, on `mod/` after the contract check under subsection (9)(a). Consumer: the step "Check architecture boundaries" of the contract job.

(9B) The run must fail where the direct source check reports a violation or an incomplete check.

(9C) The workflow `.github/workflows/architecture-check.yml` must run the tests of the direct source check, `ci/test_check_architecture.py`, on —

  (a) a pull request to the production branch that is not a draft and changes `ci/check_architecture.py`, `ci/test_check_architecture.py` or that workflow, when opened, synchronised, reopened or marked ready for review; and

  (b) manual dispatch.

  Consumer: the `on` block and the job condition of `.github/workflows/architecture-check.yml`.

  [Explanatory Note: the check takes under a second and runs on every run. Its tests take about a minute, so they run only when the check or its tests change.]

(10) A step that reads a value from the targets file must fail where the value cannot be read.

(11) Each Java installation used by the build matrix must be the exact build shown —

| Java | Distribution | Version |
|---|---|---|
| 17 | Zulu | `17.0.1` |
| 21 | Oracle | `21.0.3` |
| 25 | Temurin | `25.0.5+8.0.LTS` |

  Consumer: the `env` block of `.github/workflows/build-matrix.yml`.

  [Explanatory Note: the accepted candidates for the alpha were compiled with these builds. A floating version changes the compiled classes, and so the hash of the jar, which the release workflow must match under section 9(8)(c).]

(12) Each Gradle invocation in the build matrix must —

  (a) disable automatic detection of Java installations;

  (b) name each Java installation it may use by path; and

  (c) run `javaToolchains` before its other tasks.

(13) A Gradle invocation in the build matrix must be repeated where, and only where, it fails and its log shows each of —

  (a) a failure to resolve or download a dependency;

  (b) an HTTP 429 response, a timeout or a reset connection; and

  (c) no failing test.

  A Gradle invocation must be made no more than three times. The wait before the second attempt must be 60 seconds, and before the third 120 seconds. Consumer: `ci/gradle_retry.sh`.

(14) The comparison of test identities must —

  (a) collect the identity `project:class#name` of each test executed by the run;

  (b) fail where no test was executed, or any test failed or was skipped; and

  (c) fail where any identity listed in `ci/baselines/test-identities.txt` was not executed.

(15) An identity may be removed from `ci/baselines/test-identities.txt` only in the pull request that removes the test.

(16) Where the input `upload_distributions` is true, each cell must upload exactly the jar named by its target's `distribution`. A cell must not do so unless every earlier step of that cell succeeded.

(17) Each run must keep, whether or not it succeeds, the test results, the report of each distribution inspection, the reports and server logs of the smoke and the runtime probe, and the report and server logs of each fixture. It must not keep any world created by them.

(18) In a cell, each fixture must be run under subsection (19) where —

  (a) the contract job has decided under subsection (20) that fixtures run;

  (b) the target's `installed_runtime` is `enabled`; and

  (c) the packaging of the cell under subsection (9)(c)(i) succeeded.

(19) A fixture is run by —

  (a) building, for the cell's target, the fixture's `gradle_task`; and

  (b) running its `script` with, in order, the repository root, the target's project, a new working directory, a download cache and its `part`, using the target's game Java.

  Consumer: the fixture steps of the cell.

(20) The contract job must decide that fixtures run where, and only where —

  (a) the run is for a pull request under subsection (2)(a), a path it changes is a trigger path of a fixture, and subsection (21) does not apply; or

  (b) the run is a manual dispatch with `run_fixtures` true.

  Consumer: `ci/fixture_gate.py`.

  [Explanatory Note: fixtures never run on a push or on a call from the release workflow. A push that lands a pull request repeats a tree that its pull-request run has already checked.]

(21) This subsection applies where the billed minutes of the repository's workflow runs created in the current calendar month, in UTC, exceed 2,500, or cannot be determined. The billed minutes of a run are the sum, over every attempt of every job, of the job's running time rounded up to a whole minute.

  [Explanatory Note: the ceiling keeps 500 of the fixed 3,000 monthly minutes (section 10) for the other checks. In a busy month, fixtures may therefore stop running on pull requests for the rest of that month. A run in which they do not run for this reason has not failed, and its summary states why (subsection (22)). Above the ceiling, fixtures still run on manual dispatch.]

(22) The contract job must state in the run's summary whether fixtures run and why. An error in deciding under subsection (20) must result in a decision that fixtures do not run, and must not fail the run.

## Section 5 - Distribution inspection

(1) The distribution inspection, `ci/inspect_distribution.py`, must fail where any of the following is not the case for the target's distributable —

  (a) `fabric.mod.json` has the identifier `uk-ticketing-mod`, the licence `MIT` and the version `mod_version` from `mod/gradle.properties`;

  (b) the `minecraft` dependency in `fabric.mod.json` equals the target's `minecraft_dependency`, and the `java` dependency is `>=` followed by the target's `java`;

  (c) each class named as a main or client entry point is in the outer jar;

  (d) the nested jars declared in `fabric.mod.json`, and those present, are exactly the target's `nested_jars`, including the `common` jar;

  (e) no class other than `module-info.class` occurs in more than one of the outer and nested jars;

  (f) no class in the `common` jar refers to `net/minecraft/`, `net/fabricmc/` or `com/mojang/`;

  (g) neither the outer jar nor the `common` jar contains test clock, testing, fixture or evidence content;

  (h) the outer jar and the `common` jar each contain `LICENSE` and `COPYRIGHT-SCOPE.md` exactly once, under `META-INF/uktm-own-work/`, byte-identical to the files at the root; and

  (i) the manual files `index.html`, `style.css` and `manual.js` are in the `common` jar, byte-identical to `user-manual/site/`, and not in the outer jar.

## Section 6 - Installed server smoke

(1) The installed server smoke, `ci/smoke_server.py`, must run the target's distributable on a Fabric dedicated server that has only the Fabric API named in the targets file beside it. It must use the target's game Java, a disposable flat world, no operator grant and no client.

(2) The smoke must refuse to run where a downloaded launcher or Fabric API does not match the hash stated in the targets file.

(3) On a first boot the smoke must verify that —

  (a) the mod loads and the nested `common` jar resolves;

  (b) with no web configuration file in the world, the web server listens on `127.0.0.1:8765`, and every listener of the server is a loopback address;

  (c) `/` and `/admin/login` return 200;

  (d) each manual page returns 200 and is byte-identical to `user-manual/site/`, and `/manual/manifest.sha256` returns 404;

  (e) every expected block, item and block-entity type is registered, and each game rule reports its default; and

  (f) a configured validator, a machine block and a web administrator can be created, and the server saves, stops and exits with status 0.

  [Explanatory Note: paragraph (b) is the check of the default web configuration on a fresh install, from the alpha exit checklist of Plan 019, section 3. The Architecture Secretary accepted the smoke's first boot as that check on #335 in comment 6896527436.]

(4) On a second boot of the same world the smoke must verify that —

  (a) the device configuration and the machine persist;

  (b) the administrator's correct password is accepted and a wrong one refused; and

  (c) the server saves, stops and exits with status 0.

(5) The smoke must fail on any crash report.

(6) The administrator's password must be random for each run. The smoke must not print or write it, and must fail if it appears in a server log.

## Section 7 - Runtime probe

(1) The static checks of the runtime probe must verify the corpus in `ci/corpus/storage-golden/` against `ci/corpus/storage-golden.sha256`, and compile and package the probe against the `common` and Gson jars taken from the distributable, without starting a server.

(2) The installed runtime probe must boot the server inputs of section 6 with the probe, and must —

  (a) record which `com.google.gson.Gson` class the mod resolves, with its loader, code source and the SHA-256 of its class file;

  (b) replay the corpus through the mod's storage codecs; and

  (c) submit a copy of the card record with schema 999.

(3) The installed runtime probe must fail where —

  (a) the origin of Gson is ambiguous or cannot be read;

  (b) the recorded origin disagrees with the Java class-load log;

  (c) any replayed file differs from its input;

  (d) the copy under subsection (2)(c) is not rejected, or is rewritten; or

  (e) the server crashes.

(4) The probe must not be packaged in any distributable.

## Section 8 - User manual

(1) The manual must be built by `user-manual/build_manual.py` from the fragments `user-manual/content/*.md`, using `markdown-it-py` version 3.0.0 as a CommonMark renderer with tables enabled. Consumers: `user-manual/build_manual.py`; the dependency step of `.github/workflows/manual-synchronization.yml`.

(2) The build must fail where —

  (a) a fragment lacks front matter, or its front matter lacks `id`, `title`, `part` or `order`;

  (b) a fragment's `part` is not one of the manual's parts;

  (c) a fragment's `id` has no navigation label; or

  (d) a navigation label has no fragment.

(3) The build must write —

  (a) `user-manual/site/index.html`, placing the fragments in order of part and then of `order`; and

  (b) `user-manual/site/manifest.sha256`, containing the payload hash.

(4) The payload hash is the SHA-256 of, for each of `index.html`, `manual.js` and `style.css` in that order, the file name, a zero byte, the file's contents and a zero byte.

(5) The page must refer to `style.css` and `manual.js` with a query `v=` followed by the first 12 hexadecimal digits of the SHA-256 of the file.

(6) The workflow `.github/workflows/manual-synchronization.yml` must run on a pull request, and on a push to the production branch, that changes —

  (a) anything under `user-manual/`;

  (b) the web templates under `mod/common/src/main/resources/assets/uk-ticketing-mod/web/templates/`;

  (c) the web package under `mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/`;

  (d) `ci/check_manual.py`; or

  (e) the workflow itself.

(7) The workflow must run `ci/check_manual.py` before the manual's own tests.

  [Explanatory Note: the manual's tests rebuild the site in place. A check run after them would compare the rebuilt site with itself.]

(8) `ci/check_manual.py` must fail where —

  (a) a build in a scratch copy fails, or does not reproduce the committed `index.html` and `manifest.sha256` byte for byte;

  (b) the committed `manifest.sha256` differs from the payload hash of the committed site; or

  (c) a link `manual/#anchor` in the web templates or the web package names an anchor that the manual page does not define.

## Section 9 - Release

(1) A release must be built by `.github/workflows/release.yml`, on the push of a tag beginning `v`.

(2) In this section, the version is the value of `mod_version` in `mod/gradle.properties`. Consumer: `ci/release_prepare.py`.

(3) The release must ship only the targets listed in `release/<version>/shipped-targets.json`, which must be a non-empty list of distinct projects listed under `implemented`.

(4) `release/<version>/accepted-candidates.json` must map each shipped target to the SHA-256 of its accepted candidate.

(5) Subject to subsection (5A), a jar is accepted for a target only if it has passed, on an installed client, each of these cases —

  (a) tooltip and component synchronisation;

  (b) a tap, with its effect on passage and on the card;

  (c) the visible configuration controls; and

  (d) a ticket machine with history.

  [Explanatory Note: these are the release acceptance cases in the alpha exit checklist of Plan 019, section 3. How native sessions are allocated and handed over is secretariat procedure.]

(5A) Where it has been decided under section 8(2) of the Packaging and Release Contents Specification that a case need not be run again on a jar, that case counts as passed for the jar.

(6) Before the build starts, the release workflow must fail where —

  (a) the tag is not `v` followed by the version;

  (b) the tagged commit is not an ancestor of `main`;

  (c) `LICENSE` or `COPYRIGHT-SCOPE.md` is absent from the root; or

  (d) `release/<version>/` lacks `RELEASE-NOTES.md`, `shipped-targets.json` or `accepted-candidates.json`, or either JSON file does not meet subsection (3) or (4).

(7) The release workflow must then call the build matrix with `upload_distributions` true.

(8) Assembly must fail where —

  (a) the download for a shipped target holds anything other than exactly the jar named by its `distribution`;

  (b) that jar's name does not contain the version;

  (c) that jar's SHA-256 differs from its accepted candidate; or

  (d) `release/<version>/example-bundle-source.json` exists and the file it names differs from its stated size or SHA-256.

  [Explanatory Note: paragraph (c) gives effect to the release condition the Architecture Secretary set on #335 in comment 6975471791: a shipped jar must be the exact jar accepted on an installed client.]

(9) Assembly must write to the release —

  (a) each shipped target's jar;

  (b) the example file under subsection (8)(d), under its stated asset name;

  (c) `LICENSE`, as `LICENSE-UKTM.txt`, and `COPYRIGHT-SCOPE.md`; and

  (d) `SHA256SUMS`, listing the SHA-256 of each other asset.

(10) The release workflow must create the release as a draft, with `release/<version>/RELEASE-NOTES.md` as its notes. Where the version contains a hyphen, it must mark the release as a pre-release.

(11) The release workflow must not publish a release.

  [Explanatory Note: publishing a draft, and the visibility of a repository, are decisions for the developer.]

## Section 10 - Use of CI minutes

(1) A pull request that adds a target, a cell, an operating system or a trigger to a workflow must state the billed minutes it adds to each run.

(2) A job that runs on a pull request or a push must use a Linux runner.

  [Explanatory Note: the account's GitHub Actions allowance is 3,000 minutes a month. The developer has ruled that it will not be extended (#341). macOS minutes are billed at ten times the Linux rate.]

## Appendix 1 - Conformity of existing work

(1) Existing work must conform to each requirement of this specification when the requirement takes effect. No departure is allowed.

## Appendix 2 - Assessment status

| Provisions | Evidence at `bf83896` |
|---|---|
| Sections 2, 3, 4(1)–(9), 4(11)–(17), 5, 6 and 7 | **Inspection** of the cited files. **Result of performing the checks:** build matrix run 50102385015 on the head `cd03070` of #18, every job successful. The tree merged as `bf83896` is the same |
| Section 4(10) | **Inspection** of `.github/workflows/build-matrix.yml`. **Result of performing the check:** the steps that read the targets file, run as GitHub runs them against a targets file lacking each value in turn, failed in every case (#18). Run 50102385015 shows the intact case |
| Section 8 | **Inspection** of the cited files. **Result of performing the check:** manual synchronisation run 47325900726 on `3a5ca59`. No file it checks has changed since |
| Section 9, except the second sentence of subsection (10) | **Inspection** of the cited files. **Result of performing the workflow:** release run 46690098114 for `v0.1.0-alpha.1` at `d97a749`. The release workflow has changed since only by adding the pre-release flag |
| Section 9(10), second sentence | **Inspection only.** No release has been built since the flag was added. The release for `v0.1.0-alpha.1` was marked as a pre-release after the workflow created it |
| Section 9(5A) | No decision has been made under it |
| Section 10 | **Inspection** of the workflows. No check exists for section 10(1). Review of the pull request enforces it |
| Sections 4(9A) to (9C) | **Inspection** of `.github/workflows/build-matrix.yml`, `.github/workflows/architecture-check.yml` and `ci/check_architecture.py` as inserted with this edition. **Result of performing the checks:** `ci/test_check_architecture.py` passed all 75 cases, including accepted and rejected references and each incomplete-check control, both locally and in the run of `.github/workflows/architecture-check.yml` on the head of the pull request that inserts these sections. The build matrix run on that head ran the step "Check architecture boundaries" successfully. Those runs are cited in the delivery note to the Registrar |
| Sections 1(1) ("fixture", "trigger path"), 3(3A), 4(2)(c) and (d), 4(9)(c)(vi), 4(17) so far as it concerns fixtures, and 4(18) to (22) | **Inspection** of `.github/workflows/build-matrix.yml`, `ci/fixture_gate.py` and `ci/README.md` as changed by this edition. **Result of performing the checks:** the decisions of `ci/fixture_gate.py` were run for a push, a manual dispatch with and without `run_fixtures`, a pull request with no trigger path, a pull request with a trigger path below and above the ceiling, an error in counting, and a missing environment; each gave the required decision, and none failed. With no fixture listed, it decides that fixtures do not run. In a repository of the project that lists a fixture, a manual dispatch ran it in every cell, and the minutes it counted agreed with an independent count by the Architecture Secretary. That run is cited in the delivery note to the Registrar |

## Appendix 3 - Source map

Links are pinned to `bf83896c1454d246ccdecb20c722d044612dccf4`.

| Provision | Source |
|---|---|
| Sections 2 and 3 | [`ci/targets.json`](https://github.com/nemoshu/UKTicketingModV2/blob/bf83896c1454d246ccdecb20c722d044612dccf4/ci/targets.json), [`ci/check_targets.py`](https://github.com/nemoshu/UKTicketingModV2/blob/bf83896c1454d246ccdecb20c722d044612dccf4/ci/check_targets.py), [`mod/build.gradle`](https://github.com/nemoshu/UKTicketingModV2/blob/bf83896c1454d246ccdecb20c722d044612dccf4/mod/build.gradle), [`mod/settings.gradle`](https://github.com/nemoshu/UKTicketingModV2/blob/bf83896c1454d246ccdecb20c722d044612dccf4/mod/settings.gradle) |
| Section 4 | [`.github/workflows/build-matrix.yml`](https://github.com/nemoshu/UKTicketingModV2/blob/bf83896c1454d246ccdecb20c722d044612dccf4/.github/workflows/build-matrix.yml), [`ci/already_verified.py`](https://github.com/nemoshu/UKTicketingModV2/blob/bf83896c1454d246ccdecb20c722d044612dccf4/ci/already_verified.py), [`ci/gradle_retry.sh`](https://github.com/nemoshu/UKTicketingModV2/blob/bf83896c1454d246ccdecb20c722d044612dccf4/ci/gradle_retry.sh), [`ci/test_identities.py`](https://github.com/nemoshu/UKTicketingModV2/blob/bf83896c1454d246ccdecb20c722d044612dccf4/ci/test_identities.py); `ci/fixture_gate.py`, inserted with this edition |
| Sections 4(9A) to (9C) | `ci/check_architecture.py`, `ci/test_check_architecture.py` and `.github/workflows/architecture-check.yml`, inserted with this edition; the step "Check architecture boundaries" of `.github/workflows/build-matrix.yml` |
| Section 5 | [`ci/inspect_distribution.py`](https://github.com/nemoshu/UKTicketingModV2/blob/bf83896c1454d246ccdecb20c722d044612dccf4/ci/inspect_distribution.py) |
| Section 6 | [`ci/smoke_server.py`](https://github.com/nemoshu/UKTicketingModV2/blob/bf83896c1454d246ccdecb20c722d044612dccf4/ci/smoke_server.py) |
| Section 7 | [`ci/runtime_probe.py`](https://github.com/nemoshu/UKTicketingModV2/blob/bf83896c1454d246ccdecb20c722d044612dccf4/ci/runtime_probe.py) |
| Section 8 | [`user-manual/build_manual.py`](https://github.com/nemoshu/UKTicketingModV2/blob/bf83896c1454d246ccdecb20c722d044612dccf4/user-manual/build_manual.py), [`.github/workflows/manual-synchronization.yml`](https://github.com/nemoshu/UKTicketingModV2/blob/bf83896c1454d246ccdecb20c722d044612dccf4/.github/workflows/manual-synchronization.yml), [`ci/check_manual.py`](https://github.com/nemoshu/UKTicketingModV2/blob/bf83896c1454d246ccdecb20c722d044612dccf4/ci/check_manual.py) |
| Section 9 | [`.github/workflows/release.yml`](https://github.com/nemoshu/UKTicketingModV2/blob/bf83896c1454d246ccdecb20c722d044612dccf4/.github/workflows/release.yml), [`ci/release_prepare.py`](https://github.com/nemoshu/UKTicketingModV2/blob/bf83896c1454d246ccdecb20c722d044612dccf4/ci/release_prepare.py) |
| Section 10 | [`ci/README.md`](https://github.com/nemoshu/UKTicketingModV2/blob/bf83896c1454d246ccdecb20c722d044612dccf4/ci/README.md); the developer's ruling on #341 |
