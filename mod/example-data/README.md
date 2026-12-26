# Example Fare Data

For the separate [2 November 2026 example](example-2026-11-02.md), see its
import instructions, price sources and 26 unavailable fares.

## Original migrated example

`v1-migrated-configuration-bundle.json` is a schema-version 1 administrator
configuration bundle. It can be submitted directly through the administrator
configuration import screen. The bundle contains only the fare-data section, so
it does not replace administrator accounts, products, concessions, devices, or
surface transport catalogues.

The bundle is intended for tests and demonstrations, not as current production
TfL data.

## Provenance

The migration utility reads the developer-supplied v1 `example-data` directory.
It preserves:

- all populated rows in the six v1 fare-scale files, including adult and
  National Rail Railcard/Gold Card tables;
- all v1 daily cap values, with identical zone-0 peak/off-peak rows collapsed
  into v2's single non-zonal bus/tram cap identity;
- the v1 adult bus/tram fare and hopper duration;
- all 112 v1 farewise station identifiers, names, zones, and station fare
  scales;
- 41 generated farewise stations for previously unmatched MTR stops on train
  routes which also contain an existing v1 farewise station, each with an
  explicit mnemonic v1-style station code;
- four separate H-platform farewise stations at Iceland Central, Nexuria North
  Valley, Nexuria South, and Ocean City Centre;
- 242 service edges and 81 internal interchange edges derived from MTR route
  platform sequences; and
- 17 directed cross-station OSIs: nine derived from v1 configuration-level
  `osiList` values, preserving their 600- or 900-second windows, and eight
  planned mandatory links between the four H-platform and non-H farewise pairs.

The generator uses the reviewed ticket-machine station names in
`v1-pom-short-names.json` for the example network. For other station codes it
derives a short name from the source station name and retains the mode
abbreviation when the name has a rail, underground, DLR or minecart suffix.
Each emitted name must be non-blank and fit the 15-character POM label.

The v1 station-level `routes` arrays are empty. Network connectivity is instead
derived from the supplied MTR MessagePack data by locating route platforms in
MTR station bounds and matching those station names to v1 farewise stations.
An unmatched MTR train station is made farewise only where at least one serving
route also contains an existing v1 farewise station. For each such route, the
migration interpolates between the nearest existing farewise stations, or uses
the one nearest station where only one side is known. It takes a median within
each service group and then across service groups, rounds to the nearest whole
or dual zone, and limits the result to zones 1-9. This prevents duplicate route
directions or stopping patterns from receiving extra weight.
Fourteen MTR names differ from their supplied v1 farewise name through spelling,
spacing, abbreviation, or compound naming. A reviewed alias table retains the
existing codes `BLV`, `HKM`, `HLP`, `HRE`, `MDN`, `MFG`, `NLK`, `OCT`, `SOH`,
`STV`, `SWJ`, `WCG`, `WCR`, and `WEE` for those stations. The report records the
MTR name and source-authored station data behind every alias.

`v1-migrated-network-report.json` records all 41 new assignments and their
underlying zone and fare-scale observations for review. These are explicit
test-data inferences, not claims about source-authored values.

Generated identifiers use short uppercase mnemonic codes such as `NXS` for
Nexuria South and `OCC` for Ocean City Centre instead of leaking MTR entity
numbers into the fare interface. Numeric suffixes distinguish sequel names,
and the four H-platform halves append `H` to their base code (`ICCH`, `NNVH`,
`NXSH`, and `OCCH`). The generator rejects missing, malformed, duplicate, or
unused code assignments.

Tariff assignment follows the v1 station model rather than MTR route labels.
For each generated station observation, the migration takes the fare scales of
the nearest existing farewise-station anchors and applies v1's absorption and
common-fallback rules. It combines observations within each service group and
then across groups by the same rules. This assigns nine generated stations to
`tfl_lu` and 32 to `tfl_lu_nr`.

Each service edge then applies the v1 rules to its two adjacent farewise
stations. The resulting 242 edges comprise 77 scale-0 (`tfl_lu`) edges, 139
scale-1 (`tfl_lu_nr`) edges, and 26 scale-2 (`nr`) edges. Exact-set v2 fare-scale
rules combine those edge attributes across a generated route, preserving the
v1 absorption result without treating a line or operator as intrinsically
fare-authoritative.

The four H-platform farewise stations are an explicit developer-supplied
exception: they have scale 2 (`nr`). Every service edge incident on an H half
therefore resolves to `nr` under adjacency and absorption. The H and non-H
halves have no no-touch internal transfer; the two directed OSIs for each pair
are the mandatory route demonstration and use a 900-second planned window.

Network nodes are separated by MTR service group. Where multiple groups serve
one farewise station, no-touch internal transfer edges connect them. This keeps
interchanges explicit and provides valid attachment points for administrator-
configured pink readers.

V1 OSIs are configuration-to-configuration. V2 stores fare-generation OSIs at
farewise-station level, so the migration retains cross-station direction and
window while omitting same-station configuration links. No supplied v1
configuration has `pink: true`; the four configured readers are therefore
developer-approved v2 additions, not migrated claims about v1 hardware. An
attribute-free path consisting only of an OSI uses the bundle's lowest-priority
TfL fare-scale fallback; paths containing travelled service edges continue to
use the more specific LU, NR, or mixed-network rules.

The network report also audits possible pink-reader placements. It records 23
transfer-edge witnesses where travelling through the interchange is shorter
and no more expensive than an avoiding route in both adult peak and off-peak
example tables. A reader at such an edge can distinguish the cheaper route
instead of requiring benefit-of-doubt treatment. Candidate findings remain an
administrator review list; only the four specifically approved entries are
installed in this example snapshot.

For developer review, the report narrows that list to four proposed readers on
specific transfer edges at Iceland Central, Mycelia Isle West Monument, Nexuria
West End, and Sherwood Junction. These are now active in the example snapshot.
All are wholly outside zone 1, use
source-authored farewise stations, and none of their witness avoiding paths uses
another configured reader.

The report also audits mandatory OSI higher fares. The eight planned H-platform
links are explicitly mandatory. Because v1 has no separate mandatory flag, the
audit provisionally treats the other nine migrated
`routeDemonstrationEligible: true` links as mandatory route evidence and says so
explicitly. It records 34 higher-fare witness journeys across all eight
H-platform OSI directions, including every available adult and Railcard
comparison. No higher-fare witness is produced for the other nine directed
links in this dataset.

The migration report compares the shortest paths. For MSP to SLS and the
reverse journey its adult off-peak comparison uses 230p. The generated
default now uses the longer zone 2 path at 200p in each direction. The
demonstrated alternative remains 270p. These figures describe the migrated
fixture only.

The v1 code supplied default adult entry charges of 1030p peak and 695p
off-peak. V2 requires explicit entry thresholds and no-entry/exit values, which
v1 did not store in this dataset; the bundle uses the established v2 fixture
values for those supplemental fields. The source files also carry no effective
date, so `2025-01-01` is a deterministic test date rather than a claim about the
public fare change date.

## Audience Standards Demonstration Fixture

Plan 014's Task 1 fixture is built through the production administrator pages
after importing this bundle. It deliberately uses fare-table rows already in
the bundle, so the route candidates exercise the same production resolver as
ordinary authored data.

Create a draft from `v1-migrated-example` and give it a unique name beginning
`audience-demo-`. Add these route descriptions:

| Route id | Operator | Description | Default | Priority |
|---|---|---|---|---:|
| `audience-demo-default` | `0` | `Default route avoiding Iceland Central` | Yes | 0 |
| `audience-demo-via-icc` | `ICC` | `Via Iceland Central pink reader` | No | 10 |

Add these route candidates:

| Field | Default candidate | Alternative candidate |
|---|---|---|
| Candidate id | `audience-demo-MTP-LIG-default` | `audience-demo-MTP-LIG-via-ICC` |
| Origin / destination | `MTP` / `LIG` | `MTP` / `LIG` |
| Route id | `audience-demo-default` | `audience-demo-via-icc` |
| Routing type | `DEFAULT` | `ALTERNATIVE` |
| Source | `OPERATOR_TABLE` | `OPERATOR_TABLE` |
| Zones | 1, 2, 3, 4 | 2, 3, 4 |
| Zone sequence | 3, 2, 1, 2, 3 | 3, 2, 3 |
| Low / high zone | 1 / 4 | 2 / 4 |
| Fare scale | `tfl_lu_nr` | `tfl_lu_nr` |
| En-route stations | none | `MTP`, `ICC`, `LIG` |
| Evidence | none | one required `PINK_READER` at `ICC` |

The alternative evidence requirement must leave `pinkCountsForHigherFare`
false. No explicit route-pricing row is required: the existing Adult
`tfl_lu_nr` fare-table rows resolve the default to £4.60 peak / £3.40 off-peak
and the alternative to £3.00 peak / £2.20 off-peak. The pink-demonstrated
alternative is therefore no more expensive than the default.

Validate the draft before publication. Strict publication must succeed so the
snapshot has maximum-journey-time coverage for `MTP` to the alternative's
en-route stations. Publish with a unique `audience-demo-` snapshot id and a
valid-from date equal to the demonstration's London railway date, then perform
Task 1 before Task 7 publishes its later fare-table change.

## Disposable Audience Review World

The checked-in `AudienceTaskFixture` seeds a fresh world for Plan 014 Task 1
and Task 10. It copies the complete example snapshot, adds the two routes above,
strictly publishes it through `JsonFareDataSnapshotStore`, and checks both
resolved public fares. It also creates one disposable administrator so Task 10
can start signed in; the full configuration export contains all sections.

From `mod/`, choose a new, disposable directory:

```text
./gradlew runAudienceTaskFixture --offline -PfixtureMode=seed -PfixtureWorld=/private/tmp/uktm-audience-review
./gradlew runAudienceTaskFixture --offline -PfixtureMode=serve -PfixtureWorld=/private/tmp/uktm-audience-review
```

The server uses the local web configuration (default `127.0.0.1:8765`). Seed
refuses to overwrite an existing directory. The only plaintext password is in
the world-local `disposable-credentials.txt` with owner-only permissions; do
not publish it. The snapshot's `validFrom` is the seed's London railway date, so
run Task 1 on that railway date. The world is test-only and must not be copied
into a production save.

For the independent Task 7 administrator rerun, use `seed-task7` instead of
`seed` with a different fresh directory. This publishes the same fare data,
creates one administrator account, and copies the active snapshot into a named
draft. The seeder checks the Adult off-peak zones 1-4 `tfl_lu_nr` row is 340p
and that the draft passenger preview shows the same starting fare. It writes
the draft ID and goal placeholder values to owner-only `task7-operator.txt`;
the existing owner-only `disposable-credentials.txt` holds the login. Only the
operator reads these files. The persona receives the approved brief and
verbatim Task 7 goal with placeholders filled, never the operator guide.

```text
./gradlew runAudienceTaskFixture --offline -PfixtureMode=seed-task7 -PfixtureWorld=/private/tmp/uktm-task7-rerun
./gradlew runAudienceTaskFixture --offline -PfixtureMode=serve -PfixtureWorld=/private/tmp/uktm-task7-rerun
```

For iteration-2 Task 2, use `seed-task2` in a fresh directory. It creates an
existing disposable customer whose username is written to owner-only
`task2-operator.txt`; start the persona signed out. For Task 9, use
`seed-task9`. It creates an active issued card and writes its number and admin
card URL to owner-only `task9-operator.txt`. Sign the administrator in using
`disposable-credentials.txt` and open that card before the persona begins.
Neither operator guide is passed to the persona; use its values only to fill
the approved goal placeholders.

```text
./gradlew runAudienceTaskFixture --offline -PfixtureMode=seed-task2 -PfixtureWorld=/private/tmp/uktm-task2
./gradlew runAudienceTaskFixture --offline -PfixtureMode=seed-task9 -PfixtureWorld=/private/tmp/uktm-task9
./gradlew runAudienceTaskFixture --offline -PfixtureMode=serve -PfixtureWorld=/private/tmp/uktm-task2
```

Task 5 has a separate, checked-in history fixture. It feeds ten accepted taps
through the production firmware and JSON repositories: ordinary rail, a
Travelcard extension, and uncapped, partly capped and fully capped bus travel.
The three completed railway days are the most recent Wednesday to Friday that
end before the seed's current railway day. Sign in the passenger using the
owner-only `task5-operator.txt` before the independent run; its card is already
associated. The file is operator material, not a persona brief.

```text
./gradlew runAudienceHistoryFixture --offline -PfixtureMode=seed -PfixtureWorld=/private/tmp/uktm-task5
./gradlew runAudienceHistoryFixture --offline -PfixtureMode=serve -PfixtureWorld=/private/tmp/uktm-task5
```

With that fixture still serving, run the populated history layout check from
`mod/`. It uses installed Google Chrome and measures document and table panel
scrolling at 320 CSS pixels before and after opening charging detail.

```text
npm install --prefix /private/tmp/uktm-history-browser playwright-core@1.56.1
NODE_PATH=/private/tmp/uktm-history-browser/node_modules node example-data/check-history-layout.mjs /private/tmp/uktm-task5/task5-operator.txt
```

For Task 3 in game, use a fresh root with
`runInGameTaskFixture -PfixtureTask=3`. Its player receives an issued card in
the main hand; the operator signs the web customer in before the run, but the
card is not associated.
`operator-credentials.txt` supplies the disposable login and the wrong-number
goal value. The real number stays in the in-game card tooltip until the
persona checks it. Follow `operator-setup.txt` for the loopback-only server
and client paths; never pass either operator file to the persona.

```text
./gradlew runInGameTaskFixture --offline -PfixtureMode=seed -PfixtureTask=3 -PfixtureRoot=/private/tmp/uktm-task3
```

## Regeneration

From `mod/`, with the local v1 directory in the v2 repository root:

```text
node example-data/migrate-v1-example-data.mjs
```

An alternative source directory, bundle output file, and report output file can
be supplied as the first, second, and third arguments. The source directory must
contain `station/`, `tfl_fare_tables/`, and `mtr-mod/`. The checked-in JSON is
tested against the production configuration-bundle decoder and Fare Finder
Core.
