# Stored Data and Interchange Formats Specification (UK Ticketing Mod)

## Explanatory Note

**Area 4. Further replacement first edition.** This edition replaces the first edition laid on 25 December 2026 at 17:33:07 UTC (`spec/uk-ticketing/4/2`) before transfer. The implementation assessed for this change is public `5aa6f9cdd687ef1dbf4e8c64d2310b369423e242`. All provisions apply on transfer to the four targets in section 1(1).

The Developer designated this area on 15 December 2026. It covers world records, the card identifier and data key, configuration and fare formats and compatibility with `v0.1.0-alpha.1`. The comparison release is `d97a7496264ed017b12ecd7e778b727f4f95d486`. The Web Routes Specification governs server settings and routes. The Configuration Import Specification (`spec/uk-ticketing/3/1`, effective 18 December 2026 at 11:21:24 UTC) governs preview, confirmation, application and recovery. Section 3 specifies the version 1 configuration format. Section 3(1E) to (1G) explains which requirements govern any further document version and preserves the version 1 input rules. The Admin Back-office Order (2026 No. 6), articles 3, 3A(2) and 12 to 15, continues to govern access and interchange.

The named consumers identify where a field, value or rule is used. Their names do not prescribe the internal class structure. Appendices record conformity, assessment and sources. A later source change cannot amend this edition.

Section 3(5)(d) applies only to indexed lookup. Without an index, this edition leaves the choice among snapshots with the same start date unspecified. The current reader takes the last of the tied files in the platform’s path order. That choice can differ from the indexed choice, as Appendix 2 records.

## Section 1 - World storage boundaries

(1) On Minecraft 1.20.1, 1.21.1, 1.21.11 and 26.3, each world must be saved so that —

  (a) Minecraft saves the items described in section 2 and the block entities described in subsection (7) in its own world files,

  (b) the ticketing service keeps a separate directory for each world and a change to one world leaves every other world’s records intact, and

  (c) the server locates the records in subsection (2) by resolving `LevelResource.ROOT` for the owning server and appending `uk_ticketing_mod`.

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

(2A) The card repository must store each card as a version 1 JSON object with `schemaVersion` and `cardState`. The filename must encode the UTF-8 card number as URL-safe Base64 without padding and end in `.json`.

(3) When reading the card file described in subsection (2A), the repository must —

  (a) return no card if the file is absent and report an unsupported schema without overwriting the file, and

  (b) for each `cardState.travelcards` entry in a version 1 file, preserve `zoneCoverage` as an array of zone numbers and `validFrom` and `validUntil` as ISO calendar dates.

> **Consumer:** Card lookup uses the encoded number. The Travelcard entitlement reader supplies the recorded dates and zone coverage to fare calculation.

(4) When writing the records in subsection (2), the writer must —

  (a) store money in integer pence and record dates and times in a form that supports Europe/London local time and railway-day calculations,

  (b) preserve the document version unless an upgrade rule below applies and leave the logs in subsection (11) without a file-level version wrapper, and

  (c) replace each card-state or fare-data file atomically.

> **Consumer:** Card, fare and history services use the stored amounts and dates.

> **Permitted choice:** A temporary file and rename or any equivalent atomic replacement method.

(5) Each tap must commit its linked card, firmware, instruction and tap updates in one transaction through a single store. Subsections (13) and (14) govern recovery.

> **Consumer:** The firmware transaction and the reopening stores use the recovery information in subsections (13) and (14).

(6) The repository for managed devices must —

  (a) treat a missing `devices/configurations.json` as an empty catalogue and leave the file absent during import preview,

  (b) write a version 1 `devices` array in that file using the fields in section 3(9), order the records by configuration number and reject duplicate numbers, and

  (c) preserve the link between each placed device and its configuration when the world reopens.

> **Consumer:** The device configuration service and the block entity reader use the configuration number for lookup.

(6A) For a validation device the writer must save `deviceId`, `form`, `mode`, `validMode`, `stationId`, `acceptsOyster`, `configurationNumber`, `busJourneyContext`, `displayLabel`, `lastResultCode`, `lastDisplayText` and `lastInteractionTime`. Station, configuration number, bus context, display text and interaction time may be absent.

(7) When saving and restoring block entities, each target’s adapter must —

  (a) include `busId`, `routeId`, `driverSessionId` and `farewiseJourneyId` in any stored bus context,

  (b) derive a validation device’s form from its block state and use the block’s mode if no mode was saved,

  (c) disable validation until reconfiguration if the saved flag indicates an invalid mode, the mode is unrecognised or the mode is incompatible with the form, and

  (d) save a ticket machine’s optional station as `stationId` and treat a missing or blank station as unassigned.

> **Consumer:** Each target’s validation device and ticket machine block entities read these fields when a chunk loads. See Appendix 3 for the adapters.

(8) To keep the last successful presentation of each card, the firmware store must —

  (a) index `presentations` by card number in version 1 of `firmware/last-presentations.json`, and

  (b) return no prior presentation if the file or entry is missing and reject an unsupported schema version.

(8A) Each entry must contain `cardNumber`, `deviceId`, `deviceClass`, `interactionTime`, `resultCode`, `firmwareAction` and `tapRecordProduced`. It may also include `stationId`, `busJourneyContext` and `oysterTapAction`.

> **Consumer:** Firmware uses the card number to retrieve the previous successful interaction.

(9) For each web session, the service must —

  (a) store one version 1 JSON document under `web/sessions/` with a `session` object containing `sessionId`, `principalType`, `principalId` (UUID), `createdAt` and `lastSeenAt` (instants) and `csrfToken`,

  (b) protect both the filename and the record as sensitive and exclude both from configuration interchange, and

  (c) never treat the act of reading the record alone as proof of authentication or continued validity.

(9A) The filename must encode the UTF-8 session identifier as URL-safe Base64 without padding and end in `.json`.

> **Consumer:** The session service uses the stored principal, activity instants and CSRF token to check requests.

(10) In maintaining Faster Universal Load instructions in `ful/pending.json`, the repository must —

  (a) read versions 1 and 2, reject other versions, leave a version 1 file unchanged until the next write and use version 2 for every write,

  (b) record the card, type, ID and issue instant of each entry in the `instructions` array, with an optional amount, Travelcard or concession,

  (c) key `applied` and `failed` by card number, list applied IDs and each failed instruction with its failure instant and reason, and treat a missing failure map as empty, and

  (d) include in a pending lookup only instructions issued by the interaction instant and exclude IDs already applied or failed for that card.

> **Consumer:** The instruction service uses the card number, issue time and outcome lists when deciding which instructions remain pending.

(10A) Each log writer must append one compact UTF-8 JSON object per line to the file for the London railway date of the event. Each railway date starts at 04:30 local time.

(11) The daily logs must be kept and queried so that —

  (a) the tap repository stores firmware taps in `tap-records/YYYY-MM-DD.jsonl`, selects the file by `interactionTime` and matches card queries by recorded card number,

  (b) the machine history repository stores events in `pom-history-events/YYYY-MM-DD.jsonl`, selects the file by `occurredAt` and preserves the event UUID, type, card, timestamp, signed amount and other recorded details,

  (c) the tap reader retains the source of any undecodable non-blank line, attempts to report the line under `tap-records/corrupt-records/` and continues reading valid entries,

  (d) the service protects diagnostic copies of the original bytes as sensitive,

  (e) recent-record queries return the newest matching entries first, and

  (f) interval queries include the start, exclude the end and return matches in chronological order.

> **Consumer:** Tap and machine history readers use the same railway-day boundary to find the files intersecting each query.

(12) When recording ticket-machine refunds, the history service must —

  (a) record a new refund as a positive credit, and

  (b) retain the negative sign of a refund recorded as a debit by alpha.1 and never allow the sign change for new refunds to replay a refund or change a historical balance.

> **Consumer:** The machine history reader and its displays use the amount recorded for each event.

(13) For each non-empty batch, the world store must —

  (a) write the version 1 undo journal `firmware-transaction.undo.json` before publishing the batch,

  (b) protect the journal as sensitive, and

  (c) treat the batch as uncommitted while the journal remains, even if every target file was written.

(13A) The journal must contain `schemaVersion` and an ordered `entries` array. Each entry must record a relative `path` within the store, flags `append` and `existed`, the previous byte `length` and a Base64 string `before`. Only replacement of an existing file needs its previous contents in `before`.

> **Consumer:** The journal reader uses each saved path, length, flag and byte string to reverse a partial batch.

(14) When dealing with an incomplete batch, the store must —

  (a) before the next batch or read through that store, remove files that did not exist, restore replaced files from saved bytes and truncate appended files to their saved lengths,

  (b) stop recovery, keep the journal and refuse the read if an existing log is missing or shorter than its saved length, and

  (c) remove the journal only after successful recovery or completion of the original batch.

(14A) Each draft must be a version 1 object containing `schemaVersion`, `draftId`, `displayName`, instants `createdAt` and `updatedAt`, a complete snapshot-shaped `snapshot` object and, where applicable, `baseSnapshotId` identifying the source snapshot.

(15) The fare draft service must —

  (a) store each draft in `fare-data/drafts/<draftId>.json` using only ASCII letters, digits, dots, underscores and hyphens in the identifier,

  (b) list drafts by descending update time, then ascending identifier,

  (c) compute validation messages from a copy of the draft payload, and

  (d) leave the published catalogue unchanged when saving a draft.

> **Consumer:** Draft lookup and listing use the identifier and update instant. Validation and preview use the stored snapshot copy.

(15A) Each administrator catalogue in subsection (2) must use `schemaVersion` 1 and the record fields in section 3(9).

(16) The services that maintain the administrator catalogues in subsection (2) must —

  (a) store Travelcard products in `products` and list available products in identifier order,

  (b) store concessions in `classes` and list the implicit standard Adult class first, then available configured classes in identifier order,

  (c) store `busRoutes` in ascending order of `routeId` and `tramStops` in ascending order of `stopId`,

  (d) treat an absent catalogue as empty and leave it absent during import preview,

  (e) on confirmed replacement, write each supplied array even if empty and preserve each omitted array under section 3(8),

  (f) retain unavailable entries on a full read and save, and

  (g) reject repeated identifiers within each array on whole-catalogue replacement.

> **Consumer:** Ticket machines read available products and concessions. Surface configuration and validation use route and stop identifiers.

(16A) The account repositories must store the `admins` array in `web/admins.json` and the `customers` array in `web/customers.json`. Both documents must use `schemaVersion` 1.

(17) In maintaining the account lists in subsection (16A), the account services must —

  (a) include in each row a UUID (`adminId` or `customerId`), `username`, `disabled`, an instant `createdAt`, `passwordHash`, `passwordSalt`, `passwordAlgorithm` and `passwordIterations`,

  (b) treat a missing account file as an empty list,

  (c) protect both files as sensitive,

  (d) ignore case when looking up a username within each list,

  (e) on a single-account update, replace rows matching the identifier or username, and

  (f) on replacement of the whole administrator list, reject duplicate identifiers and case-insensitive duplicate usernames.

> **Consumer:** Administrator and customer authentication use separate account lists and credential fields.

> **Permitted choice:** Initialisation may store an empty list.

(18) For the cards associated with a customer, the service must —

  (a) store `associatedCards` in the customer row as an array of non-blank card number strings and treat the numbers as a set, so that repeating an association leaves one reference regardless of array order, and

  (b) list the numbers in ascending order and resolve each against the separate card store.

> **Consumer:** The customer service reads the associations when listing linked cards.

(18A) The rail-to-tram gateline file must use `schemaVersion` 1 and the two `gatelineSettings` fields in section 3(8).

(19) In maintaining the rail-to-tram settings, the gateline service must —

  (a) return no links and a zero-second window if the file is absent, without creating a file,

  (b) store the absorption window in non-negative whole seconds,

  (c) preserve disabled links even where they share an endpoint with an enabled link,

  (d) allow each rail station and each tram stop to occur at most once in its respective role among the enabled links, and

  (e) support lookup in both directions.

> **Consumer:** Gateline processing uses the enabled endpoint index and the absorption interval in seconds.

(20) The `cardState` object in each card file must —

  (a) contain `cardNumber`, `internalId` (UUID), `balance`, `terminated`, `concessionEntitlement`, `travelcards`, `capLedgers`, `hopperState` and `appliedFulInstructionIds`,

  (b) keep the optional `journeyState`, `lastSuccessfulTap` and `lastTransaction` distinct, and

  (c) retain the identifier of each instruction when it is applied.

> **Consumer:** The card service resolves item references against the card store. Instruction processing uses the applied IDs to prevent repeat application.

(20A) The journey record must contain `origin`, `originalTouchInTime`, `status`, `deposit`, `committedFare`, `routingTraces` and `osiHistory`.

(21) To preserve the history of a journey, the service must —

  (a) retain the optional fields `priorTouchOutStation`, `priorTouchOutTime`, `sameStationExit`, `journeyChainId` and `priorTouchOutDeviceId`, subject to section 4 where the exit device is missing, and

  (b) keep the original entry instant when continuing the journey.

> **Consumer:** Journey continuation, fare calculation and interchange checks use the original instant, prior exit and recorded route history.

(21A) The store must preserve the transaction UUID, kind, instant, balance movements and any reversal snapshot with its before and after journey, cap and hopper states.

(22) When attributing an interaction to a transaction —

  (a) the tap reader must use `transactionId` and must never substitute `cardStateVersionHint`,

  (b) the writer must keep `fareAssessments`, `journeyChainId` and the reversal references with the recorded interaction, and

  (c) history readers must never infer missing attribution by applying present fares or entitlements to earlier records.

> **Consumer:** History and reversal services use the stored transaction and journey references.

## Section 2 - Minecraft card representation

(1) Each target must —

  (a) display the name **Nautilus Card** to the player, and

  (b) retain the registered item identifier `uk-ticketing-mod:oyster_card` independently of the display name.

> **Consumer:** Minecraft resolves saved inventory entries through each target’s item registry.

(1A) The item must carry only the card reference. A matched client and server must resolve that reference to the same logical card.

(2) To store the card reference on the item, the adapter must use —

  (a) on 1.20.1, the NBT compound `uk_ticketing_mod` with integer `schemaVersion` equal to 1 and non-blank string `cardNumber`, and

  (b) on 1.21.1, 1.21.11 and 26.3, the persistent data component `uk-ticketing-mod:card_number` with its network codec.

> **Consumer:** Each target’s card item adapter reads the saved number. The component codecs on the three newer targets persist and synchronise it.

(3) An inventory item without a valid card identity must not acquire a fabricated identity merely by reading it. The applicable issue or replacement operation must assign the identity through the established service.

## Section 3 - Configuration interchange and snapshots

(1) The version 1 administrator configuration document must be a JSON object. For each supplied section the importer must check names, shapes, values and references under subsections (8) to (10C).

(1A) The importer must check `schemaVersion` independently at the document root and in each supplied snapshot without rounding, truncating, wrapping or unwrapping arrays.

(1B) At both levels the importer must accept exact numeric forms of `1`, including `1.0` and `1e0`. It must reject `"1.0"`, missing versions, `null`, `true` and unsupported numbers.

(1C) The importer must accept the string `"1"` for a snapshot `schemaVersion`.

> **Permitted choice:** The importer may also accept the string `"1"` for the document `schemaVersion`.

> **Consumer:** The bundle decoder selects the document version. The strict fare decoder and snapshot constructor enforce the snapshot version.

(1D) The document must represent configuration, including settings scheduled to take effect later.

(1E) Where another specification of the project, or an implementation plan while it governs the work, requires a further configuration document version of a build, the importer and exporter must apply those requirements to that version only for the builds, targets and period they cover.

(1F) For a document within subsection (1E), the importer must treat that further version as supported at the root under subsection (1B). Subsection (10) applies to each snapshot except for the additional fields expressly permitted in that version. The importer must check the snapshot version independently under subsections (1A) to (1C). It must reject the additional fields in a version 1 document.

(1G) Subsection (2) applies to the further version as it applies to version 1. Support for the further version must preserve the importer’s acceptance and rejection rules for version 1 documents.

> **Consumer:** The configuration bundle decoder checks the document version and the permitted fields. The strict snapshot reader checks the independent snapshot version. The import service and the export writer enforce subsection (2).

(2) To protect account data in version 1 documents, the codec and the import and export workflows must —

  (a) exclude customer accounts, card associations, balances, sessions, plaintext credentials and operational history from the document, and

  (b) protect stored administrator credentials used for restoration under articles 3, 3A(2) and 12–15 of the Admin Back-office Order (2026 No. 6) and sections 2 to 4 of the Configuration Import Specification.

(3) Ordinary draft publication must reject reuse of an existing published snapshot ID. Section 3(5) of the Configuration Import Specification governs confirmed import.

(3A) A published snapshot identifier must contain only ASCII letters, digits, dots, underscores and hyphens.

(4) To maintain the publication index, the store must —

  (a) write `fare-data/index.json` as a version 1 object with `schemaVersion` and a `snapshots` array whose rows give each snapshot’s `snapshotId`, ISO calendar date `validFrom` and `file` path relative to `fare-data/`,

  (b) write each complete snapshot to the path given by `file`, namely `snapshots/<snapshotId>.json`, using the identifier in subsection (3A), and

  (c) order the rows by ascending date, then ascending identifier.

> **Consumer:** The catalogue reader resolves each relative file name and uses the snapshot ID and date to locate the applicable data.

(5) To find the snapshot for a requested date, the reader must —

  (a) if there is an index, reject an unsupported index version and load the files listed in a supported index,

  (b) if there is no index, support lookup by scanning `snapshots/*.json`,

  (c) in a reloading repository, consult the stored files on every lookup, and

  (d) select the latest start date on or before the requested date, returning no snapshot if none qualifies and, where an index is used and several snapshots share the selected date, choosing the snapshot with the greatest identifier in the order in subsection (4)(c).

> **Consumer:** Fare Finder and settlement use the applicable published snapshot for the requested date.

(6) When withdrawing or replacing published snapshots, the service must —

  (a) permit withdrawal only if the snapshot starts strictly after the active date and remove both the catalogue row and the file on confirmation,

  (b) on confirmed replacement, write the supplied snapshots and replacement index and remove unreferenced snapshot JSON files, and

  (c) leave a version 1 index with an empty array if the replacement is empty.

(7) When preparing a version 1 export, the exporter must —

  (a) include all published snapshots, including those due to take effect later, subject to paragraph (b), and leave unpublished drafts in the store under section 1(15),

  (b) omit each same-station link with both device groups empty from the export copy and leave the stored record intact,

  (c) before download, display a prominent notice outside the document identifying each omitted link by ID, station and snapshot and pointing to the upgrade guidance, and

  (d) require renewed confirmation if the list of omissions changes.

(7A) The version 1 importer must reject `fareDataDrafts`.

> **Consumer:** The export confirmation page uses the list of omissions. The bundle writer serialises the remaining configuration for resubmission.

(8) In processing the root members of a version 1 document —

  (a) the writer must emit `schemaVersion` as numeric 1 and encode any `exportedAt` as an ISO-8601 instant, and the reader must treat a missing or null `exportedAt` as absent,

  (b) the reader must distinguish an omitted section from an empty replacement, and

  (c) the reader must enforce the shape and checks in the following table for each supplied section.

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

(10C) To validate the `administratorAccounts` array, the importer must —

  (a) require each row to use the stored administrator account format in section 1(17)(a) and reject unrecognised field names and the credential-redaction marker, and

  (b) check account identities against the uniqueness rule in section 1(17)(f).

> **Consumer:** The strict fare decoder and reference index check the snapshot fields. The administrator account reader and credential verifier use the account fields.

## Section 4 - Alpha compatibility and evidence

(1) When opening alpha.1 interchange records on the same Minecraft version, the reader must —

  (a) keep the station and treat the exit device as unknown if `priorTouchOutDeviceId` is absent,

  (b) preserve the meaning of station-based links between different stations, and

  (c) continue to read a same-station link with no groups.

(1A) The interchange editor must flag a same-station link with no groups for repair.

(1B) The upgrade guidance must explain how to restore a match by configuring both device groups.

(1C) When checking a submitted same-station link, the importer must —

  (a) at both preview and confirmation, use the catalogue as it would stand after import, including the retained catalogue if no replacement is supplied, and

  (b) reject the link if either group is missing, a placed device ID is malformed or an ID equals a managed configuration number.

(1D) The service must handle device groups on interchange links so that —

  (a) within one station, `fromDeviceIds` and `toDeviceIds` identify the validation devices of the first and second gatelines respectively, and a match requires non-empty disjoint groups, exit through the first group and re-entry through the second, subject to paragraph (b),

  (b) a non-directional link also permits the reverse, and

  (c) a link between different stations has both groups empty.

> **Consumer:** The interchange editor flags legacy links. The importer validates device groups. Journey matching uses the saved exit and the re-entry device. Export uses the omission rule in section 3(7).

(1E) On a same-target upgrade from alpha.1 the implementation must preserve the card registration, data key and readers for alpha records. The reader must open the existing world data without submitting it for import.

(2) Before claiming unchanged compatibility for complete alpha data, the assessment must cover each supported same-target upgrade using a versioned alpha fixture and verify the reopened stores under section 5(1).

(3) Where a disposition is given under section 3(5) of the Technical Specifications Act for data of an earlier release —

  (a) the readers, writers and release guidance must follow that disposition, and

  (b) the released alpha.1 files and original evidence must remain intact.

(4) When upgrading valid `v0.1.0-alpha.1` data on the same Minecraft version on any target in section 1(1), the implementation must —

  (a) keep items, placed validators, ticket machines and the managed-device catalogue usable unchanged, resolve the carried number against the copied card store, preserve block identity, form, mode, station and configuration links and never infer a missing reference from the balance or another item,

  (b) accept unchanged cards, instructions, presentations, tap and machine history and interrupted transaction journals under section 1 and record the exit device for new exits where known,

  (c) read valid web settings, accounts, associations and sessions unchanged, including bootstrap administrator accounts, and apply section 2 of the Web Routes Specification to invalid settings,

  (d) read fare snapshots, their index, drafts, product and surface catalogues, concessions, fallback fares and rail-to-tram settings unchanged, and

  (e) apply section 3 and subsection (1C) when reading released version 1 configuration documents.

(4A) This edition does not support moving a world between Minecraft versions or downgrading the mod.

> **Consumer:** World readers use the original file and item keys. The import service checks older documents under the same rules as newly submitted documents.

## Section 5 - Assessment and conformity

(1) To assess storage, the assessor must use synthetic fixtures in disposable directories, preserve the source stores and —

  (a) record the exact source, packages, build, target, runtime, fixture hashes, expected changes and observed results,

  (b) exercise compatible reads, an update and a restart,

  (c) check, for each versioned reader, rejection of unsupported versions and preservation of affected bytes on rejection,

  (d) exercise completion and interrupted recovery of transactions, and

  (e) exclude personal records, credentials and operational stores from the evidence.

(2) To assess configuration interchange, the assessor must —

  (a) exercise an unsupported field, invalid versions at both levels, invalid references, omitted sections and explicit replacements,

  (b) for a same-station link saved without groups, verify the notice and omission on export, resubmission of that export, rejection of the original link and unchanged source files through preview and export,

  (c) distinguish fresh-world example import under section 7 of the Packaging and Release Contents Specification from the same-version upgrade in section 4, and

  (d) check resubmission of a valid export, inclusion of future published configuration and exclusion of operational data.

(3) Where a scheduled demonstration depends on configuration, its record must —

  (a) distinguish the original observations from later runs, and

  (b) identify the fixture digest, implementation revision, initial snapshot, setup results and subsequent publication identity.

(3A) Article 6 of the UK Ticketing Mod Audience and Interaction Standards Order (2026 No. 1) applies to the tasks in subsection (3).

(4) By the time this edition takes effect —

  (a) existing work must conform and its assessment must be complete, and

  (b) the record for each provision must distinguish source inspection, checks available and checks performed and must identify the fixture covered by each result.

## Appendix 1 - Conformity of existing work

No temporary departure is proposed. Section 5(4) fixes conformity at transfer. The assessment in Appendix 2 covers the revisions identified there. Recheck later changes before transfer.

## Appendix 2 - Assessment status

| Provisions | Assessment and remaining work |
|---|---|
| Section 1 | Source inspection and shared Java checks cover the record families, interrupted writes and reopening. On the tested alpha batches, 16 interruptions recovered and four shortened logs required repair. The four completed controls survived. The change at `cbde2732` keeps absent catalogues absent on preview. |
| Section 2 | Source inspection covered all four card adapters. The same-version dedicated-server trials described below preserved the tested registered item, stored number and corresponding card. |
| Section 3 | The assessed readers reopened published and future snapshots. The public version 1 decoder at `05221a9eff278382b2ba68e993f9597dd7113d70` rejected `2` in the version 1 envelope. Prepared-store trials covered the released example, omitted records and replay refusal. The example used SHA-256 `8f242ef2c8f7fea136785d3e0d187ef64d367be38a5a1dcdbec58e55c61e6cb0`. The integrated version checks rejected fractional, wrapping and array values. The export check verified omission of an ineffective link from the copy, notice, renewed confirmation on a changed list, resubmission and preservation of the original files. Shared Java checks on `5c0960a4` with equal dates selected `x-b` over `x` using the generated index and `x.json` after removal of that index, in both publication orders. |
| Section 3(1E)–(1G) | No further document version applies to the assessed public build. Using the released example identified above, the public decoder at `5aa6f9cd` made the expected decision for 19 version values at each of the two levels with each of the four target Gson libraries. All 152 checks ran on Java 17. They assess decoding only. The version 1 account exclusions are unchanged. Assess any additional version against its own authority and these safeguards in the build to which it applies. |
| Section 4 | On 24 December 2026 each of the four released alpha.1 servers wrote a separate synthetic world. An alpha.1 control and a build from `63407afc27d06a330a1ffc2fc93f9f3021b89ffe` reopened copies on the same target. Eight ticketing files per copy were unchanged before the next tap. Both paths completed the journey for £2.80, leaving £47.20. A second candidate start retained two taps and one card. This covers only the tested fixtures. Source comparison of the tested world readers from `63407afc` to `5c0960a4` covered the catalogue change in #37 and the guidance, editor, import and export changes in #38–#40, with #37’s four absent catalogues checked by the shared Java test `previewLeavesAbsentCataloguesAbsentUntilConfirmed` and no further installed run. |
| Section 5 | Records distinguish source comparisons, shared Java checks, browser trials and installed server observations. The installed observations apply to the named builds only. The upgrade fixture does not discharge the separate audience demonstration. |

The [operator guidance and editor checks](https://github.com/nemoshu/UKTicketingModV2/pull/38#issuecomment-8062140581), [version checks](https://github.com/nemoshu/UKTicketingModV2/pull/39#issuecomment-8062342654) and [interchange checks](https://github.com/nemoshu/UKTicketingModV2/pull/40#issuecomment-8062715175) are on public `main` at `5c0960a4e1f7efe906a950440cbd8c655b1e0801`. The final reviewed tree matched the landed tree. The local combination passed 704 common cases. All seven [matrix checks](https://github.com/nemoshu/UKTicketingModV2/actions/runs/51763858543/attempts/2) passed after a retry of the Java download and the dependent identity check. The [manual check](https://github.com/nemoshu/UKTicketingModV2/actions/runs/51765557127) passed. The earlier keyboard trials at `f7fd62e45fb22097ab28e3a731db033e9f59c620` covered the repair flag, warning, download and resubmission at 1280 and 320 CSS pixels, including a separate 320-pixel trial without scripts. The original fare files remained unchanged.

## Appendix 3 - Source map

Unless marked otherwise, the implementation links point to public `5c0960a4e1f7efe906a950440cbd8c655b1e0801`. Separate links preserve earlier comparisons and the applicable specification references. The names identify consumers and evidence without prescribing implementation structure.

| Provisions | Pinned source or assessment |
|---|---|
| 1(1)–(2) | [World directory](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/WorldTicketingDirectory.java) |
| 1(1), 1(6A)–(7) and 2, Minecraft 1.20.1 | [Root](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-1.20.1/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/service/ServerTicketingServices.java) · [Registration](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-1.20.1/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/registry/ModItems.java) · [Card adapter](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-1.20.1/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/adapter/MinecraftCardItemAdapter.java) · [Validator](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-1.20.1/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/block/entity/ValidationDeviceBlockEntity.java) · [Ticket machine](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-1.20.1/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/block/entity/PassengerOperatedMachineBlockEntity.java) |
| 1(1), 1(6A)–(7) and 2, Minecraft 1.21.1 | [Root](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-1.21.1/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/service/ServerTicketingServices.java) · [Registration](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-1.21.1/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/registry/ModItems.java) · [Card adapter](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-1.21.1/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/adapter/MinecraftCardItemAdapter.java) · [Card codecs](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-1.21.1/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/adapter/CardIdentityCodecs.java) · [Validator](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-1.21.1/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/block/entity/ValidationDeviceBlockEntity.java) · [Ticket machine](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-1.21.1/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/block/entity/PassengerOperatedMachineBlockEntity.java) |
| 1(1), 1(6A)–(7) and 2, Minecraft 1.21.11 | [Root](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-1.21.11/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/service/ServerTicketingServices.java) · [Registration](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-1.21.11/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/registry/ModItems.java) · [Card adapter](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-1.21.11/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/adapter/MinecraftCardItemAdapter.java) · [Card codecs](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-1.21.11/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/adapter/CardIdentityCodecs.java) · [Validator](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-1.21.11/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/block/entity/ValidationDeviceBlockEntity.java) · [Ticket machine](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-1.21.11/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/block/entity/PassengerOperatedMachineBlockEntity.java) · [station fields](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-1.21.11/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/block/entity/StoredDeviceFields.java) |
| 1(1), 1(6A)–(7) and 2, Minecraft 26.3 | [Root](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-26.3/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/service/ServerTicketingServices.java) · [Registration](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-26.3/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/registry/ModItems.java) · [Card adapter](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-26.3/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/adapter/MinecraftCardItemAdapter.java) · [Card codecs](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-26.3/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/adapter/CardIdentityCodecs.java) · [Validator](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-26.3/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/block/entity/ValidationDeviceBlockEntity.java) · [Ticket machine](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-26.3/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/block/entity/PassengerOperatedMachineBlockEntity.java) · [station fields](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/mc-26.3/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/block/entity/StoredDeviceFields.java) |
| 1(2)–(5) | [Web Routes Specification](https://github.com/nemoshu/UKTicketingModV2/blob/63407afc27d06a330a1ffc2fc93f9f3021b89ffe/specifications/web-routes.md) · [Travelcard entitlement](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/common/TravelcardEntitlement.java) · [Configuration Import Specification, first edition](https://github.com/nemoshu/UKTicketingModV2/blob/3ce266ee75203d87448fea0a2f3f0cf61fa396d9/specifications/configuration-import.md) |
| 1(6) | [managed-device catalogue](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/JsonValidationDeviceConfigurationRepository.java) · [device record](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/ValidationDeviceConfiguration.java) |
| 1(8)–(9A) | [firmware store](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/JsonFirmwareStateRepository.java) · [last successful presentation](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/firmware/FirmwarePresentationRecord.java) · [session repository](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/auth/JsonWebSessionRepository.java) · [session record](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/auth/WebSession.java) |
| 1(10)–(11) | [instruction repository](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/JsonFulInstructionRepository.java) · [failure](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/oyster/FulInstructionFailure.java) · [instruction](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/oyster/FulInstruction.java) · [London railway date](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/common/RailwayClock.java) |
| 1(10A)–(12) | [tap repository](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/JsonTapRecordRepository.java) · [firmware tap](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/firmware/FirmwareTapRecord.java) · [machine history repository](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/JsonPomHistoryEventRepository.java) · [machine event](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/service/PomHistoryEvent.java) · [Refund decision](https://github.com/nemoshu/UKTicketingModV2/pull/8#issuecomment-7388253535) |
| 1(13)–(15) | [world store](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/JournaledFileStore.java) · [firmware transaction](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/JsonFirmwareTransaction.java) · [fare draft](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/service/JsonAdminFareDataDraftRepository.java) · [draft service](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/service/AdminFareDataDraftService.java#L129-L169) |
| 1(15A)–(16) | [Travelcard products](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/JsonTravelcardProductRepository.java) · [Concession classes](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/JsonConcessionClassRepository.java) · [Surface transport](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/JsonSurfaceTransportCatalogueRepository.java) |
| 1(16A)–(19) | [administrator accounts](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/auth/JsonWebAdminAccountRepository.java) · [customer accounts](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/auth/JsonWebCustomerAccountRepository.java) · [customer service](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/customer/CustomerBackOfficeService.java) · [gateline settings file](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/JsonGatelineProcessingSettingsRepository.java) · [enabled set](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/oyster/GatelineLinkageSet.java) |
| 1(2A)–(3) and 1(20)–(22) | [card store](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/JsonOysterCardRepository.java) · [stored card](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/oyster/OysterCardState.java) · [journey record](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/oyster/JourneyState.java) · [transaction trace](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/oyster/OysterTransactionTrace.java) · [reversal snapshot](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/oyster/ReversibleTransactionSnapshot.java) |
| 3(1)–(7A) | [publication store](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/fares/JsonFareDataSnapshotStore.java) · [date lookup](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/fares/JsonFareDataRepository.java) · [reloading repository](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/fares/ReloadingFareDataRepository.java) · [version 1 configuration export](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/service/AdminConfigurationBundleService.java#L80-L127) · [version 1 codec](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/service/AdminConfigurationBundleCodec.java#L43-L55) |
| 3(1E)–(1G) | [Bundle reader and writer](https://github.com/nemoshu/UKTicketingModV2/blob/5aa6f9cdd687ef1dbf4e8c64d2310b369423e242/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/service/AdminConfigurationBundleCodec.java) · [Import and export service](https://github.com/nemoshu/UKTicketingModV2/blob/5aa6f9cdd687ef1dbf4e8c64d2310b369423e242/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/service/AdminConfigurationBundleService.java) |
| 3(8)–(9) | [Bundle encoder and decoder](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/service/AdminConfigurationBundleCodec.java) · [Concession repository](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/JsonConcessionClassRepository.java) · [Concession record](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/ConcessionClassConfiguration.java) |
| 3(10)–(10B) | [Fare snapshot codec](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/fares/FareDataJsonCodec.java) · [snapshot reader](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/fares/FareDataJsonCodec.java#L126-L264) · [nested record readers](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/fares/FareDataJsonCodec.java#L266-L626) · [snapshot constructor](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/fares/FareDataSnapshot.java#L35-L88) · [reference index](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/fares/FareDataIndex.java) |
| 1(9), 1(16A)–(18) and 3(8)–(10C) | [bundle field lists](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/service/AdminConfigurationBundleCodec.java#L43-L115) · [account and credential reader](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/auth/JsonWebAdminAccountRepository.java#L130-L172) · [catalogue and device readers](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/service/AdminConfigurationBundleCodec.java#L320-L409) · [gateline reader](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/service/AdminConfigurationBundleCodec.java#L410-L457) · [shared value adapters](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/TicketingGson.java) · [Administrator-account reader](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/auth/JsonWebAdminAccountRepository.java) · [Customer repository](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/auth/JsonWebCustomerAccountRepository.java) · [Session repository](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/auth/JsonWebSessionRepository.java) · [Session service](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/auth/WebSessionService.java) |
| 4(1)–(1D) | [Gateline decision](https://github.com/nemoshu/UKTicketingModV2/pull/11#issuecomment-7410033927) · [Link validation](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/fares/FareDataModel.java#L155-L170) · [Matching](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/core/fares/DefaultFareFinderCore.java#L270-L301) |
| 2, 4(1E) and 4(2)–(4A) | [Card ID disposition](https://github.com/nemoshu/UKTicketingModV2/pull/2#issuecomment-7380146272) · [Earlier hosted checks](https://github.com/nemoshu/UKTicketingModV2/actions/runs/49653633962) · [Public alpha release](https://github.com/nemoshu/UKTicketingModV2/releases/tag/v0.1.0-alpha.1) |
| 5(2) | [Configuration Import Specification](https://github.com/nemoshu/UKTicketingModV2/blob/63407afc27d06a330a1ffc2fc93f9f3021b89ffe/specifications/configuration-import.md) · [Packaging and Release Contents Specification](https://github.com/nemoshu/UKTicketingModV2/blob/63407afc27d06a330a1ffc2fc93f9f3021b89ffe/specifications/packaging.md) |
| 1(6), 1(16) and 5 | [Managed devices](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/JsonValidationDeviceConfigurationRepository.java) · [Surface catalogue](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/JsonSurfaceTransportCatalogueRepository.java) · [Travelcards](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/JsonTravelcardProductRepository.java) · [Concessions](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/JsonConcessionClassRepository.java) |
| 3(1)–(1C), 3(7)–(7A) and 4(1A)–(1D) | [Version checks](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/service/AdminConfigurationBundleCodec.java) · [Interchanges](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/service/AdminInterchangePolicy.java) · [Export](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/service/AdminConfigurationBundleService.java) · [Upgrade guidance](https://github.com/nemoshu/UKTicketingModV2/blob/5c0960a4e1f7efe906a950440cbd8c655b1e0801/user-manual/content/surface-admin-fare-data.md) |
| 1(6)–(7) and 1(18A)–(19), earlier comparisons | [Managed-device repository](https://github.com/nemoshu/UKTicketingModV2/blob/05221a9eff278382b2ba68e993f9597dd7113d70/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/JsonValidationDeviceConfigurationRepository.java) · [Gateline settings repository](https://github.com/nemoshu/UKTicketingModV2/blob/05221a9eff278382b2ba68e993f9597dd7113d70/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/JsonGatelineProcessingSettingsRepository.java) · [Validation device source](https://github.com/nemoshu/UKTicketingModV2/blob/05221a9eff278382b2ba68e993f9597dd7113d70/mod/mc-1.20.1/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/block/entity/ValidationDeviceBlockEntity.java) · [Ticket machine source](https://github.com/nemoshu/UKTicketingModV2/blob/05221a9eff278382b2ba68e993f9597dd7113d70/mod/mc-1.20.1/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/block/entity/PassengerOperatedMachineBlockEntity.java) |
