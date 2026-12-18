# Packaging and Release Contents Specification (UK Ticketing Mod)

## Explanatory Note

**Area:** area 9 of the [specification programme](https://github.com/nemoshu/secretariat/blob/main/programmes/uk-ticketing-mod.md), designated by the developer on 15 December 2026 and varied on 18 December 2026: contents and layout of the distributed files, descriptors, notices and release acceptance conditions, and the generators for device models, textures and sounds. **Edition:** first edition. **Made by:** the Secretary of Programming, acting as the Infrastructure Secretary. **Verified against:** `main` at `319e4f7e3870100fcdd160788599157c7ac0b41d`.

This specification states what a released file contains. The [Infrastructure Specification](infrastructure.md) states how the files are built, inspected and released, and this specification does not repeat it. The content of the user manual is area 7.

Text in square brackets marked "Explanatory Note" explains and does not bind. A line beginning "Consumer:" names the code or check that uses or enforces the value before it, as section 3(4) of the Technical Specifications Act requires.

## Section 1 - Interpretation and application

(1) In this specification —

  "**common jar**" means the nested jar `uk-ticketing-common-<version>.jar`;

  "**distribution inspection**" means `ci/inspect_distribution.py`;

  "**outer jar**" means the jar of the mod for one target, without the jars nested in it;

  "**target**" means a project listed under `implemented` in `ci/targets.json`; and

  "**version**" means the value of `mod_version` in `mod/gradle.properties`.

(2) This specification applies to every target.

## Section 2 - The jar for a target

(1) The jar for a target must be named `uk-ticketing-mod-<project>-<version>.jar`. Consumer: `distribution` in `ci/targets.json`.

(2) The jar must nest exactly these libraries, each once —

| Library | Version |
|---|---|
| Gson, for `mc-1.21.11` | 2.13.2 |
| Gson, for every other target | 2.10.1 |
| Jetty `http`, `io`, `security`, `server`, `servlet` and `util` | 11.0.19 |
| Jetty Jakarta Servlet API | 5.0.2 |
| The common jar | the version |

  Consumer: `nested_jars` in `ci/targets.json`.

  [Explanatory Note: Minecraft 26.3 supplies and runs its own Gson 2.14.0, so the nested copy is not used there.]

(3) The jar must not contain SLF4J, which the game supplies. Consumer: `DistributableWebDependenciesTest`.

(4) The common jar must be byte-identical in the jars of every target in a release.

(5) The web pages, their styles and the user manual must be in the common jar and not in the outer jar. Consumer: `DistributableWebDependenciesTest`.

(6) Two builds of the same commit with the same tools must give byte-identical jars.

## Section 3 - Descriptor

(1) `fabric.mod.json` must state as the minimum `fabricloader` version the loader version in the target's `launcher_url` in `ci/targets.json`. Consumer: the distribution inspection.

(2) `fabric.mod.json` must state as the minimum `fabric-api` version the version in the target's `fabric_api_url` in `ci/targets.json`, without its Minecraft suffix. Consumer: the distribution inspection.

(3) A change to either version in `ci/targets.json` must make the matching change to `fabric.mod.json` in the same pull request.

  [Explanatory Note: those are the versions that the installed checks run. Raising one therefore raises the minimum for users too.]

(4) The `homepage`, `issues` and `sources` contacts must point to the public repository of the mod.

## Section 4 - Notices

(1) The outer jar must contain `META-INF/UKTM-THIRD-PARTY.txt`, which must state where the third-party notices are.

(2) The common jar must contain, under `META-INF/uktm-third-party/` —

  (a) the licence text of each nested library;

  (b) the notice file of each nested library that has one;

  (c) the terms and attributions of any other third-party material that a nested library contains; and

  (d) a statement of where the source of each nested library can be obtained.

(3) `README.txt` in that directory must name each nested library, with its version and the targets that use it.

(4) The files under subsections (1) and (2) must be exactly the source files in the repository, once each and byte-identical. Consumer: the distribution inspection.

(5) The notices inside a nested library must not be removed or changed.

(6) Where a nested library is added, removed or changed in version, the same change must update the files under subsection (2).

## Section 5 - Sounds

(1) `mod/sound-provenance.json` must record, for each shipped sound, its SHA-256, its source and whether it is a recording. Consumer: `ValidationSoundResourcesTest`, as to the SHA-256.

(2) Every target must ship the same sounds.

(3) A synthetic sound must not be described as a recording.

(4) A recording made by someone else may be shipped only where `mod/SOUND_SOURCES.md` states its author, title, source, licence and any edits.

(5) Where a recording of the real device is available on terms that allow it to be shipped, it must be used in preference to a synthetic sound.

  [Explanatory Note: the developer's direction on #326, to use authentic sounds as far as possible. The barrier sounds and the emergency fare sounds are still synthetic.]

(6) `tools/generate_device_sounds.py` must require an output directory, and must refuse to overwrite a file whose content differs from its own output. Consumer: `tools/test_generate_device_sounds.py`.

## Section 6 - Models and textures

(1) The textures must be the output of `tools/generate_device_textures.py`.

(2) Every block model other than `barrier_upper_target` and `ticket_machine` must be the output of `tools/generate_device_models.py`.

(3) Each of those tools must write its output for every target.

(4) The textures must not reproduce an operator's logo, the contactless symbol, a Minecraft texture or an external font.

(5) Where the form of a device changes, the new form must be compared with photographs of the real device before it is accepted.

  [Explanatory Note: the developer's direction on #311. Drawings in a standard do not show the physical form.]

## Section 7 - Example configuration

(1) The example configuration must be published as a separate file of the release, and must not be in any jar.

(2) The mod must not import the example configuration into a world automatically.

(3) The release notes and the manual must not describe the example fares as current official fares.

## Section 8 - Release notes and acceptance

(1) `RELEASE-NOTES.md` for a release must state —

  (a) for each shipped target, the Minecraft, Java, Fabric Loader and Fabric API versions and the name of the jar;

  (b) that payments are simulated;

  (c) which sounds are synthetic;

  (d) whether data from an earlier version can be used;

  (e) that the project is independent of transport operators and of Minecraft's owners; and

  (f) the other limits known at release.

(2) Where a jar's SHA-256 differs from that of its accepted candidate, the Architecture Secretary must decide, before the new value is recorded, whether the cases in section 9(5) of the Infrastructure Specification must be run again.

(3) Where a class or resource in the jar has changed, the decision under subsection (2) must state why any case not run again is unaffected.

## Appendix 1 - Conformity of existing work

(1) Existing work must conform to each requirement of this specification when the requirement takes effect, except as stated in paragraph (2).

(2) The files of release `v0.1.0-alpha.1` need not be changed.

  [Explanatory Note: its jar for Minecraft 1.20.1 accepts any version of Fabric API. This is corrected on `main`.]

## Appendix 2 - Assessment status

| Provisions | Evidence |
|---|---|
| Section 2(1) to (5) | **Result of performing the check:** on 18 December 2026, the four jars of `v0.1.0-alpha.1` and the files on `main` were compared with these provisions. All agreed |
| Section 2(6) | **Result of performing the check:** each jar of `v0.1.0-alpha.1`, built by the release workflow, is byte-identical to its accepted candidate, which was built separately |
| Section 3(1) and (2) and section 4(4) | **Result of performing the check:** on 18 December 2026, the distribution inspection was run on the four jars of `v0.1.0-alpha.1` and on eight altered copies. It reported each wrong minimum and each missing, altered or added notice, and no other new error. The inspection of newly built jars of all four targets passed in [run 50293693344](https://github.com/nemoshu/UKTicketingModV2/actions/runs/50293693344) |
| Section 4(1) to (3) and (5) | **Inspection** of the notices in the four jars. The notices under section 4(2) were not compared again with the libraries' own sources |
| Section 3(3) and section 4(6) | These requirements apply on each change |
| Section 3(4) | **Inspection** of the four descriptors |
| Section 5(1) and (2) | **Result of performing the check:** on 18 December 2026, the six sounds in each of the four jars matched `mod/sound-provenance.json` |
| Section 5(3) to (6) | **Inspection** of `mod/SOUND_SOURCES.md` and `mod/sound-provenance.json`. The search recorded there on 13 November 2026 found no barrier recording ready to ship. **Result of performing the check** for (6): the two cases of `tools/test_generate_device_sounds.py` |
| Section 6(1) to (3) | **Result of performing the check:** on 18 December 2026, with Pillow 11.1.0, the textures and block models of every target were deleted and regenerated. All 56 textures and the 44 block models in subsection (2) were byte-identical |
| Section 6(4) | **Inspection** of `tools/generate_device_textures.py`, which takes no image or font as input |
| Section 6(5), section 8(2) and (3) | These requirements apply on each change |
| Section 7 and section 8(1) | **Inspection** of the four jars, the release notes and the manual for `v0.1.0-alpha.1` |

## Appendix 3 - Source map

Links are pinned to `319e4f7e3870100fcdd160788599157c7ac0b41d`. Where a file exists for each target, the link is to the one for Minecraft 1.20.1.

| Provision | Source |
|---|---|
| Section 2 | [`targets.json`](https://github.com/nemoshu/UKTicketingModV2/blob/319e4f7e3870100fcdd160788599157c7ac0b41d/ci/targets.json), [`build.gradle`](https://github.com/nemoshu/UKTicketingModV2/blob/319e4f7e3870100fcdd160788599157c7ac0b41d/mod/build.gradle), [`build.gradle`](https://github.com/nemoshu/UKTicketingModV2/blob/319e4f7e3870100fcdd160788599157c7ac0b41d/mod/mc-1.20.1/build.gradle), [`DistributableWebDependenciesTest.java`](https://github.com/nemoshu/UKTicketingModV2/blob/319e4f7e3870100fcdd160788599157c7ac0b41d/mod/mc-1.20.1/src/test/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/DistributableWebDependenciesTest.java) |
| Section 3 | [`fabric.mod.json`](https://github.com/nemoshu/UKTicketingModV2/blob/319e4f7e3870100fcdd160788599157c7ac0b41d/mod/mc-1.20.1/src/main/resources/fabric.mod.json), [`inspect_distribution.py`](https://github.com/nemoshu/UKTicketingModV2/blob/319e4f7e3870100fcdd160788599157c7ac0b41d/ci/inspect_distribution.py) |
| Section 4 | [`UKTM-THIRD-PARTY.txt`](https://github.com/nemoshu/UKTicketingModV2/blob/319e4f7e3870100fcdd160788599157c7ac0b41d/mod/mc-1.20.1/src/main/resources/META-INF/UKTM-THIRD-PARTY.txt), [`README.txt`](https://github.com/nemoshu/UKTicketingModV2/blob/319e4f7e3870100fcdd160788599157c7ac0b41d/mod/common/src/main/resources/META-INF/uktm-third-party/README.txt), [`COPYRIGHT-SCOPE.md`](https://github.com/nemoshu/UKTicketingModV2/blob/319e4f7e3870100fcdd160788599157c7ac0b41d/COPYRIGHT-SCOPE.md) |
| Section 5 | [`sound-provenance.json`](https://github.com/nemoshu/UKTicketingModV2/blob/319e4f7e3870100fcdd160788599157c7ac0b41d/mod/sound-provenance.json), [`SOUND_SOURCES.md`](https://github.com/nemoshu/UKTicketingModV2/blob/319e4f7e3870100fcdd160788599157c7ac0b41d/mod/SOUND_SOURCES.md), [`ValidationSoundResourcesTest.java`](https://github.com/nemoshu/UKTicketingModV2/blob/319e4f7e3870100fcdd160788599157c7ac0b41d/mod/mc-1.20.1/src/test/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/block/ValidationSoundResourcesTest.java), [`generate_device_sounds.py`](https://github.com/nemoshu/UKTicketingModV2/blob/319e4f7e3870100fcdd160788599157c7ac0b41d/tools/generate_device_sounds.py), [`test_generate_device_sounds.py`](https://github.com/nemoshu/UKTicketingModV2/blob/319e4f7e3870100fcdd160788599157c7ac0b41d/tools/test_generate_device_sounds.py) |
| Section 6 | [`generate_device_textures.py`](https://github.com/nemoshu/UKTicketingModV2/blob/319e4f7e3870100fcdd160788599157c7ac0b41d/tools/generate_device_textures.py), [`generate_device_models.py`](https://github.com/nemoshu/UKTicketingModV2/blob/319e4f7e3870100fcdd160788599157c7ac0b41d/tools/generate_device_models.py) |
| Sections 7 and 8 | [`RELEASE-NOTES.md`](https://github.com/nemoshu/UKTicketingModV2/blob/319e4f7e3870100fcdd160788599157c7ac0b41d/release/0.1.0-alpha.1/RELEASE-NOTES.md), [`example-bundle-source.json`](https://github.com/nemoshu/UKTicketingModV2/blob/319e4f7e3870100fcdd160788599157c7ac0b41d/release/0.1.0-alpha.1/example-bundle-source.json), [`accepted-candidates.json`](https://github.com/nemoshu/UKTicketingModV2/blob/319e4f7e3870100fcdd160788599157c7ac0b41d/release/0.1.0-alpha.1/accepted-candidates.json); Plan 019, for the conditions carried over |
