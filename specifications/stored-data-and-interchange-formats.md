# Stored Data and Interchange Formats Specification (UK Ticketing Mod)

## Explanatory Note

**Area 4. First edition.** This edition describes the stored formats and interchange behaviour at public `5c0960a4e1f7efe906a950440cbd8c655b1e0801`. All provisions apply on transfer to the four targets in section 1(1).

The Developer designated this area on 15 December 2026. It covers world records, the card identifier and data key, configuration and fare formats and compatibility with `v0.1.0-alpha.1`. The comparison release is `d97a7496264ed017b12ecd7e778b727f4f95d486`. The Web Routes Specification governs server settings and routes. The Configuration Import Specification (`spec/uk-ticketing/3/1`, effective 18 December 2026 at 11:21:24 UTC) governs preview, confirmation, application and recovery. Section 3 below specifies the version 1 configuration format. The Admin Back-office Order (2026 No. 6), articles 3, 3A(2) and 12 to 15, continues to govern access and interchange.

The named consumers identify where a field, value or rule is used. Their names do not prescribe the internal class structure. Appendices record conformity, assessment and sources. A later source change cannot amend this edition.

Section 3(5)(d) applies only to indexed lookup. Without an index, this edition leaves the choice among snapshots with the same start date unspecified. The current reader takes the last of the tied files in the platform’s path order. That choice can differ from the indexed choice, as Appendix 2 records.

## Section 1 - World storage boundaries

(1) On Minecraft 1.20.1, 1.21.1, 1.21.11 and 26.3 the server must resolve `LevelResource.ROOT` for the owning server and append `uk_ticketing_mod` for the paths in subsection (2).

  (a) Minecraft must save the items in section 2 and block entities in subsection (7) in its own world files.

  (b) A change to one world must leave all other worlds’ records intact.

> **Consumer:** Each target’s `ServerTicketingServices` passes the resolved path to the shared world directory and repositories.

(2) The world store must keep the following record families at the listed relative paths.

| Records | Stored location relative to the world ticketing directory | Principal consumers |
|---|---|---|
| Card records, Faster Universal Load instructions, firmware state and taps | `cards/`, `ful/`, `firmware/`, `tap-records/` | Card services, firmware and presentations that depend on recorded state |
| Ticket-machine history events | `pom-history-events/` | Ticket-machine and applicable back-office history |
| Unpublished fare drafts | `fare-data/drafts/` | Fare-data editors, validation and preview |
| Published fare snapshots | `fare-data/` | Fare Finder, validation, settlement and fare-data administration |
| Managed device settings | `devices/configurations.json` | Managed device lookup and back-office configuration |
| Gateline linkage settings | `gateline-linkages/config.json` | Validation and gateline-linkage administration |
| Travelcard products, concessions and surface catalogue | `admin/travelcard-products.json`, `admin/concession-classes.json`, `admin/surface-transport.json` | Ticket machines, validation and the matching back-office editors |
| Web configuration, accounts and sessions | `web/config.json`, `web/customers.json`, `web/admins.json`, `web/sessions/` | Web server configuration, authentication and the corresponding account services. Section 2 of the Web Routes Specification governs the operator's configuration file. |

> **Consumer:** The last column identifies the principal readers for each location.

> **Permitted choice:** Repositories may share a storage implementation if they preserve the record boundaries and read and write contracts.

(3) The card repository must store a version 1 JSON object with `schemaVersion` and `cardState` in the file identified by subsection (20).

  (a) The reader must return no card for an absent record and report an unsupported schema without overwriting it.

  (b) For each `cardState.travelcards` entry the repository must preserve `zoneCoverage` as an array of zone numbers and `validFrom` and `validUntil` as ISO calendar dates.

> **Consumer:** Card lookup uses the encoded number. The Travelcard entitlement reader supplies the recorded dates and zone coverage to fare calculation.

(4) Money must be stored in integer pence.

  (a) Dates and times must support Europe/London local time and railway-day calculations.

  (b) Writers must preserve the document version unless an upgrade rule below applies. The logs in subsection (11) must have no file-level version wrapper.

  (c) Each card-state or fare-data file replacement must be atomic.

> **Consumer:** Card, fare and history services use the stored amounts and dates.

> **Permitted choice:** A temporary file and rename or any equivalent atomic replacement method.

(5) Each tap must commit its linked card, firmware, instruction and tap updates in one transaction through a single store. Subsections (13) and (14) govern recovery.

> **Consumer:** The firmware transaction and the reopening stores use the recovery information in subsections (13) and (14).

(6) The managed-device repository must keep a version 1 `devices` array in `devices/configurations.json` with the fields in section 3(9).

  (a) The reader must treat a missing file as an empty catalogue. Import preview must leave it absent.

  (b) The writer must order records by configuration number and reject duplicate numbers.

  (c) Reopening must preserve the link between each placed device and its configuration.

> **Consumer:** The device configuration service and the block entity reader use the configuration number for lookup.

(7) Each validation device must save its block entity fields `deviceId`, `form`, `mode`, `validMode`, `stationId`, `acceptsOyster`, `configurationNumber`, `busJourneyContext`, `displayLabel`, `lastResultCode`, `lastDisplayText` and `lastInteractionTime`. Station, configuration number, bus context, display text and interaction time may be absent.

  (a) A stored bus context must carry `busId`, `routeId`, `driverSessionId` and `farewiseJourneyId`.

  (b) The reader must derive form from the block state and use the block’s mode if the saved mode is absent.

  (c) A saved invalid flag, an unrecognised mode or a mode incompatible with the form must disable validation until reconfiguration.

  (d) A ticket machine must save its optional station as `stationId` and treat a missing or blank station as unassigned.

> **Consumer:** Each target’s validation device and ticket machine block entities read these fields when a chunk loads. See Appendix 3 for the adapters.

(8) The version 1 firmware store must index `presentations` by card number in `firmware/last-presentations.json`.

  (a) Each last successful presentation must contain `cardNumber`, `deviceId`, `deviceClass`, `interactionTime`, `resultCode`, `firmwareAction` and `tapRecordProduced`. It may include `stationId`, `busJourneyContext` and `oysterTapAction`.

  (b) The reader must return no prior presentation for a missing file or entry and reject an unsupported schema version.

> **Consumer:** Firmware uses the card number to retrieve the previous successful interaction.

(9) The session repository must store one version 1 JSON document per session under `web/sessions/`. Its filename must encode the UTF-8 session identifier as URL-safe Base64 without padding and end in `.json`.

  (a) The `session` object must contain `sessionId`, `principalType`, `principalId` (UUID), `createdAt` and `lastSeenAt` (instants) and `csrfToken`.

  (b) The service must protect the filename and record as sensitive and exclude both from configuration interchange.

  (c) The service must never treat reading a session record alone as proof of authentication or continued validity.

> **Consumer:** The session service uses the stored principal, activity instants and CSRF token to check requests.

(10) The Faster Universal Load repository must read versions 1 and 2 of `ful/pending.json` and reject other versions.

  (a) The writer must use version 2. Reading version 1 must leave the file unchanged until the next write.

  (b) Each entry in the `instructions` array must identify its card, type, ID and issue instant. It may carry an amount, Travelcard or concession.

  (c) The repository must key `applied` and `failed` by card number, listing applied IDs and each failed instruction with failure instant and reason. A missing failure map must read as empty.

  (d) A pending lookup must include only instructions issued by the interaction instant and exclude IDs already applied or failed for that card.

> **Consumer:** The instruction service uses the card number, issue time and outcome lists when deciding which instructions remain pending.

(11) Log writers must append one compact UTF-8 JSON object per line to the file for the London railway date of the event. Each date starts at 04:30 local time.

  (a) The tap repository must store firmware taps in `tap-records/YYYY-MM-DD.jsonl` using `interactionTime` and match card queries by recorded card number.

  (b) The machine history repository must store events in `pom-history-events/YYYY-MM-DD.jsonl` using `occurredAt` and preserve the event UUID, type, card, timestamp, signed amount and other recorded details.

  (c) For an undecodable non-blank tap line, the reader must retain the source, attempt to report the line under `tap-records/corrupt-records/` and continue reading valid entries.

  (d) The service must protect diagnostic copies of the original bytes as sensitive.

  (e) Recent-record queries must return the newest matching entries first.

  (f) Interval queries must include the start, exclude the end and return matches in chronological order.

> **Consumer:** Tap and machine history readers use the same railway-day boundary to find the files intersecting each query.

(12) A refund recorded as a debit by alpha.1 must retain its negative sign.

  (a) New ticket-machine refunds must record the credit as positive.

  (b) The sign change must never replay a refund or change a historical balance.

> **Consumer:** The machine history reader and its displays use the amount recorded for each event.

(13) The world store must write `firmware-transaction.undo.json` before publishing a non-empty batch.

  (a) A version 1 journal must contain `schemaVersion` and an ordered `entries` array. Each entry must record a relative `path` within the store, flags `append` and `existed`, previous byte `length` and Base64 string `before`. Only replacement of an existing file needs its previous contents in `before`.

  (b) The store must protect the journal as sensitive.

  (c) The store must treat a batch with a remaining journal as uncommitted even if every target file was written.

> **Consumer:** The journal reader uses each saved path, length, flag and byte string to reverse a partial batch.

(14) The store must recover an incomplete batch before the next batch or read through that store.

  (a) Recovery must remove files that did not exist, restore replaced files from saved bytes and truncate appended files to the saved length.

  (b) If an existing log is missing or shorter than that length, the store must stop recovery, keep the journal and refuse the read.

  (c) The store must remove the journal only after successful recovery or completion of the original batch.

(15) The repository must store each draft in `fare-data/drafts/<draftId>.json` using only ASCII letters, digits, dots, underscores and hyphens in the identifier.

  (a) The version 1 object must contain `schemaVersion`, `draftId`, `displayName`, instants `createdAt` and `updatedAt`, a complete snapshot-shaped `snapshot` object and, where applicable, `baseSnapshotId` identifying the source snapshot.

  (b) The service must list drafts by descending update time, then ascending identifier.

  (c) Validation must compute messages from a copy of the payload.

  (d) Saving a draft must leave the published catalogue unchanged.

> **Consumer:** Draft lookup and listing use the identifier and update instant. Validation and preview use the stored snapshot copy.

(16) The administrator catalogues in subsection (2) must use `schemaVersion` 1 and the record fields in section 3(9).

  (a) The Travelcard catalogue must store `products` and list available products in identifier order.

  (b) The concession catalogue must store `classes` and list the implicit standard Adult class first, then available configured classes in identifier order.

  (c) The surface catalogue must store `busRoutes` by `routeId` and `tramStops` by `stopId`, each in ascending order.

  (d) The readers must treat an absent catalogue as empty. Import preview must leave it absent.

  (e) Confirmed replacement must write each supplied array, even if empty, and preserve an omitted array under section 3(8).

  (f) A full read and save must retain unavailable entries.

  (g) Whole-catalogue replacement must reject repeated identifiers within each array.

> **Consumer:** Ticket machines read available products and concessions. Surface configuration and validation use route and stop identifiers.

(17) Account repositories must store `admins` in `web/admins.json` and `customers` in `web/customers.json` as arrays in documents with `schemaVersion` 1.

  (a) Each row must contain a UUID (`adminId` or `customerId`), `username`, `disabled`, an instant `createdAt`, `passwordHash`, `passwordSalt`, `passwordAlgorithm` and `passwordIterations`.

  (b) The reader must treat a missing account file as an empty list.

  (c) The services must protect both files as sensitive.

  (d) Username lookup must ignore case within each list.

  (e) A single-account update must replace rows matching the identifier or username.

  (f) Whole-list administrator replacement must reject duplicate identifiers and case-insensitive duplicate usernames.

> **Consumer:** Administrator and customer authentication use separate account lists and credential fields.

> **Permitted choice:** Initialisation may store an empty list.

(18) Each customer row must also contain `associatedCards`, an array of non-blank card number strings.

  (a) The service must treat the numbers as a set regardless of array order. Repeating an association must leave one reference.

  (b) The service must list the numbers in ascending order and resolve each against the separate card store.

> **Consumer:** The customer service reads the associations when listing linked cards.

(19) The rail-to-tram gateline file must use `schemaVersion` 1 and the two `gatelineSettings` fields in section 3(8).

  (a) An absent file must yield no links and a zero-second window without creating a file.

  (b) The writer must store the window in non-negative whole seconds.

  (c) The writer must preserve disabled links even where they share an endpoint with an enabled link.

  (d) The enabled set must use each rail station and each tram stop at most once in its respective role.

  (e) Lookup must work in both directions.

> **Consumer:** Gateline processing uses the enabled endpoint index and the absorption interval in seconds.

(20) The card filename must encode the UTF-8 card number as URL-safe Base64 without padding and end in `.json`.

  (a) The card must store `cardNumber`, `internalId` (UUID), `balance`, `terminated`, `concessionEntitlement`, `travelcards`, `capLedgers`, `hopperState` and `appliedFulInstructionIds`.

  (b) The writer must keep optional `journeyState`, `lastSuccessfulTap` and `lastTransaction` distinct.

  (c) Applying an instruction must preserve its identifier in the card record.

> **Consumer:** The card service resolves item references against the card store. Instruction processing uses the applied IDs to prevent repeat application.

(21) The journey record must contain `origin`, `originalTouchInTime`, `status`, `deposit`, `committedFare`, `routingTraces` and `osiHistory`.

  (a) The writer must preserve optional `priorTouchOutStation`, `priorTouchOutTime`, `sameStationExit`, `journeyChainId` and `priorTouchOutDeviceId`. Section 4 governs a missing exit device.

  (b) The service must keep the original entry instant when continuing a journey.

> **Consumer:** Journey continuation, fare calculation and interchange checks use the original instant, prior exit and recorded route history.

(22) The store must preserve the transaction UUID, kind, instant, balance movements and any reversal snapshot with its before and after journey, cap and hopper states.

  (a) The tap reader must use `transactionId` to identify a transaction and must never substitute `cardStateVersionHint`.

  (b) The writer must keep `fareAssessments`, `journeyChainId` and the reversal references with the recorded interaction.

  (c) History readers must never infer missing attribution by applying present fares or entitlements to earlier records.

> **Consumer:** History and reversal services use the stored transaction and journey references.

## Section 2 - Minecraft card representation

(1) The item must retain the registered identifier `uk-ticketing-mod:oyster_card` independently of its display name.

  (a) The visible name must be **Nautilus Card**.

> **Consumer:** Minecraft resolves saved inventory entries through each target’s item registry.

(2) The item must carry only the card reference. A matched client and server must resolve it to the same logical card.

  (a) The 1.20.1 adapter must use the NBT compound `uk_ticketing_mod` with integer `schemaVersion` equal to 1 and non-blank string `cardNumber`.

  (b) The 1.21.1, 1.21.11 and 26.3 adapters must use the persistent data component `uk-ticketing-mod:card_number` with its network codec.

> **Consumer:** Each target’s card item adapter reads the saved number. The component codecs on the three newer targets persist and synchronise it.

(3) An inventory item without a valid card identity must not acquire a fabricated identity merely by reading it. The applicable issue or replacement operation must assign the identity through the established service.

## Section 3 - Configuration interchange and snapshots

(1) The version 1 administrator configuration document must be a JSON object. For each supplied section the importer must check names, shapes, values and references under subsections (8) to (10C).

(1A) The importer must check `schemaVersion` independently at the document root and in each supplied snapshot without rounding, truncating, wrapping or unwrapping arrays.

(1B) At both levels the importer must accept exact numeric forms of `1`, including `1.0` and `1e0`. It must reject `"1.0"`, missing versions, `null`, `true` and unsupported numbers.

(1C) The importer must accept the string `"1"` for a snapshot `schemaVersion`.

> **Permitted choice:** The importer may also accept the string `"1"` for the document `schemaVersion`.

> **Consumer:** The bundle decoder selects the document version. The strict fare decoder and snapshot constructor enforce the snapshot version.

(2) The document must represent configuration, including settings scheduled to take effect later.

  (a) The document must exclude customer accounts, card associations, balances, sessions, plaintext credentials and operational history.

  (b) The codec and import and export workflows must protect stored administrator credentials used for restoration under articles 3, 3A(2) and 12–15 of the Admin Back-office Order (2026 No. 6) and sections 2 to 4 of the Configuration Import Specification.

(3) Ordinary draft publication must reject reuse of an existing published snapshot ID. Section 3(5) of the Configuration Import Specification governs confirmed import.

(4) The publication store must maintain `fare-data/index.json` as a version 1 object with `schemaVersion` and a `snapshots` array.

  (a) Each row must match its snapshot’s `snapshotId` and ISO calendar date `validFrom` and give its `file` path relative to `fare-data/`.

  (b) The store must write complete snapshots under `snapshots/<snapshotId>.json` using only ASCII letters, digits, dots, underscores and hyphens in the identifier.

  (c) Rows must be ordered by ascending date, then ascending identifier.

> **Consumer:** The catalogue reader resolves each relative file name and uses the snapshot ID and date to locate the applicable data.

(5) Date lookup must select the latest snapshot start date on or before the requested date, returning no snapshot if none qualifies.

  (a) Where an index exists the reader must load the listed files and reject an unsupported index version.

  (b) Without an index the reader must support lookup by scanning `snapshots/*.json`.

  (c) The reloading repository must consult the stored files on each lookup.

  (d) Where lookup uses the index and several snapshots have the selected start date, it must select the snapshot with the greatest identifier in the order in subsection (4)(c).

> **Consumer:** Fare Finder and settlement use the applicable published snapshot for the requested date.

(6) The service must permit withdrawal only for a snapshot starting strictly after the active date.

  (a) Confirmed withdrawal must remove the catalogue row and file.

  (b) Confirmed replacement must write the supplied snapshots and replacement index and remove unreferenced snapshot JSON files.

  (c) An empty replacement must leave a version 1 index with an empty array.

(7) The version 1 export must include all published snapshots, including those due to take effect later, subject to paragraph (b).

  (a) Unpublished drafts must remain in the store under section 1(15). The importer must reject `fareDataDrafts`.

  (b) The exporter must omit each same-station link with both device groups empty from the export copy and leave the stored record intact.

  (c) Before download the exporter must prominently identify every omitted link by ID, station and snapshot and point to the upgrade guidance. The notice must remain outside the document.

  (d) The exporter must require renewed confirmation if that list changes.

> **Consumer:** The export confirmation page uses the list of omissions. The bundle writer serialises the remaining configuration for resubmission.

(8) The version 1 writer must emit `schemaVersion` as numeric 1.

  (a) The writer must encode any `exportedAt` as an ISO-8601 instant. The reader must treat a missing or null value as absent.

  (b) The reader must distinguish an omitted section from an empty replacement.

  (c) The reader must enforce the following shapes and checks for supplied sections.

| Optional root members | Reader shape and consumer |
|---|---|
| `administratorAccounts` | Array of account objects, decoded by `JsonWebAdminAccountRepository.readAccountJson`. The bundle decoder checks unique account IDs and case-insensitive usernames. |
| `fareDataSnapshots` | Array of snapshot objects, each checked by `FareDataJsonCodec.decodeStrictAdminSubmission`. The bundle decoder requires snapshot IDs to be unique in the array. |
| `travelcardProducts`, `concessionClasses`, `busRoutes`, `tramStops`, `validationDevices` | Arrays of objects. `AdminConfigurationBundleCodec` checks the allowed fields and the matching configuration decoders and constructors supply the value and reference checks. |
| `gatelineSettings` | Object with `inGatelineExitAbsorptionWindowSeconds` and a `linkages` array. `AdminConfigurationBundleCodec` checks duplicate linkage IDs and constructs `GatelineProcessingSettings` and `GatelineLinkageSet`. |

> **Consumer:** The replacement service uses the presence of each section to decide which stored records to replace.

(9) The catalogue and device readers must accept only the field names listed for each supplied object below and enforce the listed checks. A listed field is mandatory only where the applicable record requires it.

| Section or nested object | Recognised fields | Reader or record checks |
|---|---|---|
| `busRoutes[]` | `routeId`, `displayName`, `available` | The bundle rejects duplicate route IDs. The record normalises the ID and uses it as the display name when no non-blank name is supplied. |
| `tramStops[]` | `stopId`, `displayName`, `available` | The bundle rejects duplicate stop IDs. The record normalises the ID and uses it as the display name when no non-blank name is supplied. |
| `travelcardProducts[]` | `id`, `displayName`, `zoneCoverage`, `fare`, `validityDays`, `available` | The record requires a non-blank ID, at least two contiguous zones, a non-negative fare and positive validity days. It supplies the ID as a missing display name and zero as a missing fare. |
| `concessionClasses[]` | `id`, `displayName`, `discountEntitlement`, `validityDays`, `available` | The bundle requires unique IDs and treats the standard Adult class as implicit. The record requires a non-blank ID and a discount entitlement, uses the ID for a missing or blank display name, and requires positive validity days when supplied. The production writer emits the discount as an object containing a string `value` and omits absent validity days. |
| `validationDevices[]` | `configurationNumber`, `form`, `mode`, `stationId`, `displayLabel`, `acceptsOyster`, `busJourneyContext` | Configuration numbers must be unique in the bundle. The record requires the number, form and mode and checks that the mode is allowed for the form. |
| `validationDevices[].busJourneyContext` | `busId`, `routeId`, `driverSessionId`, `farewiseJourneyId` | When supplied as an object, the bundle checks its field names before decoding the enclosing device. |
| `gatelineSettings.linkages[]` | `linkageId`, `railStationId`, `tramStopId`, `enabled` | The bundle requires the linkage array and unique linkage IDs. Each linkage record requires its ID and both station references. |

> **Consumer:** The device and catalogue repositories and gateline settings service use these records. Device validation also consumes the bus journey context for bus readers.

(10) The importer must validate each `fareDataSnapshots` entry as a strict administrative submission and reject top-level fields outside the table, including a snapshot-local `travelcardProducts` member.

| Purpose | Fields | Shape and interpretation |
|---|---|---|
| Identity | `schemaVersion`, `snapshotId`, `validFrom` | Version 1, a non-blank identifier and an ISO calendar date. All three are required. |
| Scales and stations | `fareScales`, `stations`, `stationGroups` | Arrays of objects. |
| Network | `transportNetwork` | An object with nodes, service and transfer edges, interchange links, pink readers and route generation settings. An omitted network is empty. |
| Fare rules and prices | `fareScaleRules`, `fareTable`, `stationPairFares`, `routeDescriptions`, `fareRouteCandidates`, `routePricing`, `alternativeFares` | Arrays of objects. |
| Charges and caps | `entryCharges`, `noEntryExitCharges`, `capIdentities`, `capLevels` | Arrays of objects. |
| Journey limits | `maximumJourneyTimePolicy`, `maximumJourneyTimeOverrides` | Policy object and override array. An omitted policy uses the default. |
| Bus and tram | `busTramFares`, `hopperWindowSeconds`, `tramEligibleTravelcardZones` | Fare array, non-negative interval in seconds and array of zone numbers. The interval defaults to zero. |
| Calendar | `publicHolidays` | Array of ISO calendar dates. |

(10A) The snapshot reader must check nested records and references, including network links, route evidence, prices, journey limits and caps. Section 4(1C) governs the device checks on submission.

(10B) The importer must retain the submitted snapshot JSON after validation.

(10C) Each `administratorAccounts` row must use the stored administrator account format in section 1(17)(a).

  (a) The importer must reject unrecognised field names and the credential-redaction marker.

  (b) The importer must check account identities under the uniqueness rule in section 1(17)(f).

> **Consumer:** The strict fare decoder and reference index check the snapshot fields. The administrator account reader and credential verifier use the account fields.

## Section 4 - Alpha compatibility and evidence

(1) On a same-target upgrade from alpha.1 the implementation must preserve the card registration, data key and readers for alpha records. The reader must open existing world data without submitting it for import.

  (a) If `priorTouchOutDeviceId` is absent the reader must keep the station and treat the exit device as unknown.

  (b) Station-based links between different stations must retain their meaning.

  (c) A same-station link with no groups must remain readable.

(1A) The interchange editor must flag a same-station link with no groups for repair.

(1B) The upgrade guidance must explain how to restore a match by configuring both device groups.

(1C) The importer must reject a supplied same-station link missing either group, a malformed placed device ID or an ID equal to a managed configuration number.

  (a) Preview and confirmation must each check the catalogue as it would stand after import, including the retained catalogue if no replacement is supplied.

(1D) Within a station `fromDeviceIds` and `toDeviceIds` must identify the validation devices of the first and second gatelines respectively.

  (a) A match must require non-empty, disjoint groups. The exit must use a device in the first group and re-entry a device in the second.

  (b) A non-directional link must also permit the reverse.

  (c) A link between different stations must have both groups empty.

> **Consumer:** The interchange editor flags legacy links. The importer validates device groups. Journey matching uses the saved exit and the re-entry device. Export uses the omission rule in section 3(7).

(2) Before claiming unchanged compatibility for complete alpha data, the assessment must cover each supported same-target upgrade using a versioned alpha fixture and verify the reopened stores under section 5(1).

(3) For each affected earlier release the specification must identify the affected data and state whether they remain usable unchanged, require a specified migration or are unsupported.

  (a) Readers, writers and release guidance must follow that disposition.

  (b) The released alpha.1 files and original evidence must remain intact.

(4) The following dispositions must apply to valid `v0.1.0-alpha.1` data on the same Minecraft version for each target in section 1(1). Moving a world between Minecraft versions or downgrading the mod is unsupported in this edition.

  (a) Items, placed validators, ticket machines and the managed-device catalogue must remain usable unchanged. The reader must resolve the carried number against the copied card store, preserve block identity, form, mode, station and configuration links and never infer a missing reference from the balance or another item.

  (b) Readers must accept unchanged cards, instructions, presentations, tap and machine history and interrupted transaction journals under section 1. New exits must record the exit device where known.

  (c) Valid web settings, accounts, associations and sessions must remain readable unchanged, including bootstrap administrator accounts. Section 2 of the Web Routes Specification governs invalid settings.

  (d) Fare snapshots, their index, drafts, product and surface catalogues, concessions, fallback fares and rail-to-tram settings must remain readable unchanged.

  (e) The version 1 reader must apply section 3 and subsection (1C) to released configuration documents.

> **Consumer:** World readers use the original file and item keys. The import service checks older documents under the same rules as newly submitted documents.

## Section 5 - Assessment and conformity

(1) The storage assessment must use synthetic fixtures in disposable directories and preserve the source stores.

  (a) The record must identify exact source, packages, build, target, runtime, fixture hashes, expected changes and observed results.

  (b) The assessment must exercise compatible reads, an update and a restart.

  (c) For each versioned reader the assessment must check rejection of unsupported versions and preservation of affected bytes on rejection.

  (d) For transactions the assessment must exercise completion and interrupted recovery.

  (e) Evidence must exclude personal records, credentials and operational stores.

(2) The interchange assessment must check resubmission of a valid export, inclusion of future published configuration and exclusion of operational data.

  (a) It must exercise an unsupported field, invalid versions at both levels, invalid references, omitted sections and explicit replacements.

  (b) For a same-station link saved without groups it must verify the notice and omission on export, resubmission of that export, rejection of the original link and unchanged source files through preview and export.

  (c) It must distinguish fresh-world example import under section 7 of the Packaging and Release Contents Specification from the same-version upgrade in section 4.

(3) When a scheduled demonstration depends on configuration, its record must identify the fixture digest, implementation revision, initial snapshot, setup results and subsequent publication identity.

  (a) The record must distinguish original observations from later runs. Article 6 of the UK Ticketing Mod Audience and Interaction Standards Order (2026 No. 1) applies to the affected tasks.

(4) Existing work must conform when this edition takes effect.

  (a) Assessments of that work must be complete by then.

  (b) The record for each provision must distinguish source inspection, checks available and checks performed. Each result must identify the fixture it covers.

## Appendix 1 - Conformity of existing work

No temporary departure is proposed. Section 5(4) fixes conformity at transfer. The assessment in Appendix 2 covers the revisions identified there. Recheck later changes before transfer.

## Appendix 2 - Assessment status

| Provisions | Assessment and remaining work |
|---|---|
| Section 1 | Source inspection and shared Java checks cover the record families, interrupted writes and reopening. On the tested alpha batches, 16 interruptions recovered and four shortened logs required repair. The four completed controls survived. The change at `cbde2732` keeps absent catalogues absent on preview. |
| Section 2 | Source inspection covered all four card adapters. The same-version dedicated-server trials described below preserved the tested registered item, stored number and corresponding card. |
| Section 3 | The assessed readers reopened published and future snapshots. The public version 1 decoder at `05221a9eff278382b2ba68e993f9597dd7113d70` rejected `2` in the version 1 envelope. Prepared-store trials covered the released example, omitted records and replay refusal. The example used SHA-256 `8f242ef2c8f7fea136785d3e0d187ef64d367be38a5a1dcdbec58e55c61e6cb0`. The integrated version checks rejected fractional, wrapping and array values. The export check verified omission of an ineffective link from the copy, notice, renewed confirmation on a changed list, resubmission and preservation of the original files. Shared Java checks on `5c0960a4` with equal dates selected `x-b` over `x` using the generated index and `x.json` after removal of that index, in both publication orders. |
| Section 4 | On 24 December 2026 each of the four released alpha.1 servers wrote a separate synthetic world. An alpha.1 control and a build from `63407afc27d06a330a1ffc2fc93f9f3021b89ffe` reopened copies on the same target. Eight ticketing files per copy were unchanged before the next tap. Both paths completed the journey for £2.80, leaving £47.20. A second candidate start retained two taps and one card. This covers only the tested fixtures. Source comparison of the tested world readers from `63407afc` to `5c0960a4` covered the catalogue change in #37 and the guidance, editor, import and export changes in #38–#40, with #37’s four absent catalogues checked by the shared Java test `previewLeavesAbsentCataloguesAbsentUntilConfirmed` and no further installed run. |
| Section 5 | Records distinguish source comparisons, shared Java checks, browser trials and installed server observations. The installed observations apply to the named builds only. The upgrade fixture does not discharge the separate audience demonstration. |

The [operator guidance and editor checks](https://github.com/nemoshu/UKTicketingModV2/pull/38#issuecomment-8062140581), [version checks](https://github.com/nemoshu/UKTicketingModV2/pull/39#issuecomment-8062342654) and [interchange checks](https://github.com/nemoshu/UKTicketingModV2/pull/40#issuecomment-8062715175) are on public `main` at `5c0960a4e1f7efe906a950440cbd8c655b1e0801`. The final reviewed tree matched the landed tree. The local combination passed 704 common cases. All seven [matrix checks](https://github.com/nemoshu/UKTicketingModV2/actions/runs/51763858543/attempts/2) passed after a retry of the Java download and the dependent identity check. The [manual check](https://github.com/nemoshu/UKTicketingModV2/actions/runs/51765557127) passed. The earlier keyboard trials at `f7fd62e45fb22097ab28e3a731db033e9f59c620` covered the repair flag, warning, download and resubmission at 1280 and 320 CSS pixels, including a separate 320-pixel trial without scripts. The original fare files remained unchanged.

## Appendix 3 - Source map

The implementation links point to public `5c0960a4e1f7efe906a950440cbd8c655b1e0801`. Separate links preserve earlier comparisons and the applicable specification references. The names identify consumers and evidence without prescribing implementation structure.

| Provisions | Pinned source or assessment |
|---|---|
| 1(1)–(2) | [World directory](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/WorldTicketingDirectory.java) |
| 1(1), 1(7) and 2, Minecraft 1.20.1 | [Root](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-1.20.1/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/service/ServerTicketingServices.java) · [Registration](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-1.20.1/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/registry/ModItems.java) · [Card adapter](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-1.20.1/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/adapter/MinecraftCardItemAdapter.java) · [Validator](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-1.20.1/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/block/entity/ValidationDeviceBlockEntity.java) · [Ticket machine](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-1.20.1/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/block/entity/PassengerOperatedMachineBlockEntity.java) |
| 1(1), 1(7) and 2, Minecraft 1.21.1 | [Root](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-1.21.1/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/service/ServerTicketingServices.java) · [Registration](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-1.21.1/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/registry/ModItems.java) · [Card adapter](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-1.21.1/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/adapter/MinecraftCardItemAdapter.java) · [Card codecs](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-1.21.1/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/adapter/CardIdentityCodecs.java) · [Validator](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-1.21.1/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/block/entity/ValidationDeviceBlockEntity.java) · [Ticket machine](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-1.21.1/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/block/entity/PassengerOperatedMachineBlockEntity.java) |
| 1(1), 1(7) and 2, Minecraft 1.21.11 | [Root](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-1.21.11/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/service/ServerTicketingServices.java) · [Registration](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-1.21.11/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/registry/ModItems.java) · [Card adapter](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-1.21.11/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/adapter/MinecraftCardItemAdapter.java) · [Card codecs](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-1.21.11/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/adapter/CardIdentityCodecs.java) · [Validator](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-1.21.11/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/block/entity/ValidationDeviceBlockEntity.java) · [Ticket machine](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-1.21.11/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/block/entity/PassengerOperatedMachineBlockEntity.java) · [station fields](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-1.21.11/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/block/entity/StoredDeviceFields.java) |
| 1(1), 1(7) and 2, Minecraft 26.3 | [Root](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-26.3/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/service/ServerTicketingServices.java) · [Registration](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-26.3/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/registry/ModItems.java) · [Card adapter](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-26.3/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/adapter/MinecraftCardItemAdapter.java) · [Card codecs](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-26.3/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/adapter/CardIdentityCodecs.java) · [Validator](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-26.3/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/block/entity/ValidationDeviceBlockEntity.java) · [Ticket machine](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-26.3/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/block/entity/PassengerOperatedMachineBlockEntity.java) · [station fields](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-26.3/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/block/entity/StoredDeviceFields.java) |
| 1(2)–(5) | [Web Routes Specification](https://github.com/nemoshu/UKTicketingModV2/blob/63407afc27d06a330a1ffc2fc93f9f3021b89ffe/specifications/web-routes.md) · [Travelcard entitlement](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/common/TravelcardEntitlement.java) · [Configuration Import Specification, first edition](https://github.com/nemoshu/UKTicketingModV2/blob/3ce266ee75203d87448fea0a2f3f0cf61fa396d9/specifications/configuration-import.md) |
| 1(6) | [managed-device catalogue](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/JsonValidationDeviceConfigurationRepository.java) · [device record](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/ValidationDeviceConfiguration.java) |
| 1(8)–(9) | [firmware store](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/JsonFirmwareStateRepository.java) · [last successful presentation](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/firmware/FirmwarePresentationRecord.java) · [session repository](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/auth/JsonWebSessionRepository.java) · [session record](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/auth/WebSession.java) |
| 1(10)–(11) | [instruction repository](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/JsonFulInstructionRepository.java) · [failure](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/oyster/FulInstructionFailure.java) · [instruction](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/oyster/FulInstruction.java) · [London railway date](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/common/RailwayClock.java) |
| 1(11)–(12) | [tap repository](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/JsonTapRecordRepository.java) · [firmware tap](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/firmware/FirmwareTapRecord.java) · [machine history repository](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/JsonPomHistoryEventRepository.java) · [machine event](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/service/PomHistoryEvent.java) · [Refund decision](https://github.com/nemoshu/UKTicketingModV2/pull/8#issuecomment-7388253535) |
| 1(13)–(15) | [world store](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/JournaledFileStore.java) · [firmware transaction](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/JsonFirmwareTransaction.java) · [fare draft](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/service/JsonAdminFareDataDraftRepository.java) · [draft service](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/service/AdminFareDataDraftService.java#L129-L169) |
| 1(16) | [Travelcard products](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/JsonTravelcardProductRepository.java) · [Concession classes](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/JsonConcessionClassRepository.java) · [Surface transport](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/JsonSurfaceTransportCatalogueRepository.java) |
| 1(17)–(19) | [administrator accounts](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/auth/JsonWebAdminAccountRepository.java) · [customer accounts](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/auth/JsonWebCustomerAccountRepository.java) · [customer service](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/customer/CustomerBackOfficeService.java) · [gateline settings file](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/JsonGatelineProcessingSettingsRepository.java) · [enabled set](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/oyster/GatelineLinkageSet.java) |
| 1(20)–(22) | [card store](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/JsonOysterCardRepository.java) · [stored card](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/oyster/OysterCardState.java) · [journey record](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/oyster/JourneyState.java) · [transaction trace](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/oyster/OysterTransactionTrace.java) · [reversal snapshot](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/oyster/ReversibleTransactionSnapshot.java) |
| 3(1)–(7) | [publication store](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/fares/JsonFareDataSnapshotStore.java) · [date lookup](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/fares/JsonFareDataRepository.java) · [reloading repository](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/fares/ReloadingFareDataRepository.java) · [version 1 configuration export](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/service/AdminConfigurationBundleService.java#L80-L127) · [version 1 codec](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/service/AdminConfigurationBundleCodec.java#L43-L55) |
| 3(8)–(9) | [Bundle encoder and decoder](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/service/AdminConfigurationBundleCodec.java) · [Concession repository](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/JsonConcessionClassRepository.java) · [Concession record](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/ConcessionClassConfiguration.java) |
| 3(10)–(10B) | [Fare snapshot codec](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/fares/FareDataJsonCodec.java) · [snapshot reader](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/fares/FareDataJsonCodec.java#L126-L264) · [nested record readers](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/fares/FareDataJsonCodec.java#L266-L626) · [snapshot constructor](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/fares/FareDataSnapshot.java#L35-L88) · [reference index](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/fares/FareDataIndex.java) |
| 1(9), 1(17)–(18) and 3(8)–(10C) | [bundle field lists](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/service/AdminConfigurationBundleCodec.java#L43-L115) · [account and credential reader](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/auth/JsonWebAdminAccountRepository.java#L130-L172) · [catalogue and device readers](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/service/AdminConfigurationBundleCodec.java#L320-L409) · [gateline reader](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/service/AdminConfigurationBundleCodec.java#L410-L457) · [shared value adapters](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/TicketingGson.java) · [Administrator-account reader](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/auth/JsonWebAdminAccountRepository.java) · [Customer repository](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/auth/JsonWebCustomerAccountRepository.java) · [Session repository](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/auth/JsonWebSessionRepository.java) · [Session service](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/auth/WebSessionService.java) |
| 4(1)–(1D) | [Gateline decision](https://github.com/nemoshu/UKTicketingModV2/pull/11#issuecomment-7410033927) · [Link validation](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/fares/FareDataModel.java#L155-L170) · [Matching](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/fares/DefaultFareFinderCore.java#L270-L301) |
| 2 and 4 | [Card ID disposition](https://github.com/nemoshu/UKTicketingModV2/pull/2#issuecomment-7380146272) · [Earlier hosted checks](https://github.com/nemoshu/UKTicketingModV2/actions/runs/49653633962) · [Public alpha release](https://github.com/nemoshu/UKTicketingModV2/releases/tag/v0.1.0-alpha.1) |
| 5(2) | [Configuration Import Specification](https://github.com/nemoshu/UKTicketingModV2/blob/63407afc27d06a330a1ffc2fc93f9f3021b89ffe/specifications/configuration-import.md) · [Packaging and Release Contents Specification](https://github.com/nemoshu/UKTicketingModV2/blob/63407afc27d06a330a1ffc2fc93f9f3021b89ffe/specifications/packaging.md) |
| 1(6), 1(16) and 5 | [Managed devices](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/JsonValidationDeviceConfigurationRepository.java) · [Surface catalogue](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/JsonSurfaceTransportCatalogueRepository.java) · [Travelcards](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/JsonTravelcardProductRepository.java) · [Concessions](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/JsonConcessionClassRepository.java) |
| 3(1)–(1C), 3(7) and 4(1A)–(1D) | [Version checks](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/service/AdminConfigurationBundleCodec.java) · [Interchanges](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/service/AdminInterchangePolicy.java) · [Export](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/service/AdminConfigurationBundleService.java) · [Upgrade guidance](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/user-manual/content/surface-admin-fare-data.md) |
| 1(6), 1(7) and 1(19), earlier comparisons | [Managed-device repository](https://github.com/nemoshu/UKTicketingModV2/blob/05221a9eff278382b2ba68e993f9597dd7113d70/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/JsonValidationDeviceConfigurationRepository.java) · [Gateline settings repository](https://github.com/nemoshu/UKTicketingModV2/blob/05221a9eff278382b2ba68e993f9597dd7113d70/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/JsonGatelineProcessingSettingsRepository.java) · [Validation device source](https://github.com/nemoshu/UKTicketingModV2/blob/05221a9eff278382b2ba68e993f9597dd7113d70/mod/mc-1.20.1/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/block/entity/ValidationDeviceBlockEntity.java) · [Ticket machine source](https://github.com/nemoshu/UKTicketingModV2/blob/05221a9eff278382b2ba68e993f9597dd7113d70/mod/mc-1.20.1/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/block/entity/PassengerOperatedMachineBlockEntity.java) |
