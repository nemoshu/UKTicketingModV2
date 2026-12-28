---
id: surface-admin-fare-data
title: Fare data drafts and snapshots
part: using
order: 900
---

Fare data is published as dated, immutable snapshots. Administrators do not
edit the active snapshot in place: they copy a published snapshot into a draft,
make changes through structured editors, and publish the validated draft under
a target snapshot id and validity date.

## Review published fare data

From **Admin Back-office**, select **Fare data**. **Published snapshots** shows
each snapshot id, validity date, stored file, and whether it is currently
**Active**. The snapshot selected for the current railway date is marked Active;
future-dated rows are not active yet.

Select **Export JSON** on a row to download that snapshot's generated route
catalogue. This is a route-catalogue export, not the document used to edit the
snapshot. Whole-configuration document transfer is described in [Exporting and
importing configuration](#surface-admin-configuration-bundle).

## Create and open a draft

1. Under **Draft snapshots**, enter an optional **Display name**.
2. Select a published **Base snapshot** to start from a complete copy, or select
   **Blank baseline** to start the first snapshot in a new world.
3. Select **Create draft**.

A blank display name becomes **Draft from** followed by the base snapshot id, or
**Blank fare data draft** for a blank baseline. The blank baseline contains the
complete snapshot schema, default route-generation and maximum-journey-time
policies, a one-hour Hopper window, and empty editable catalogues. Add records
in the dependency order described below before using it for travel.

The new draft opens immediately. Existing drafts remain listed on **Fare data**
with their draft id, optional base, current target id and date, update time, and
either **Valid** or a defect count. Select **Open** to continue one.

The draft page shows its metadata, current whole-snapshot validation report,
structured-editor links, route-catalogue preview, and publishing form. Changes
are saved to the draft only and do not affect live fare calculation until a
snapshot is published and becomes applicable.

Draft editing never changes a published snapshot.

## Use a structured editor

Open an editor from **Structured editors**. Each page first shows the records
currently in the draft and then the identified fields used to create or update
a record. Dynamic references such as stations, nodes, fare scales, route
descriptions, route candidates, and cap identities are selected from that
draft where a selector is provided.

For lists, use commas or spaces as shown in the field’s example. For gateline
devices, enter one id per line. Enter money in whole pence. Zone fields
accept positive zone numbers and ranges where the editor permits them.

Select **Edit** where a row provides it to load that record into the form. On
other pages, submitting the same displayed key updates the existing row.
Select **Delete** to begin removal. Most rows use a separate confirmation page;
network links and cap rules instead require the **Confirm deletion** checkbox
beside their delete button. A removal that would break a remaining reference is
rejected without changing the draft.

Rejected submissions list the defects detected and preserve the submitted
values. Correct the listed fields and submit again. Return to **Fare Data
Draft** after a set of edits to see the resulting whole-draft validation and
route preview.

## Stations and the transport network

Use these editors in dependency order when building new network data:

| Editor | Main controls |
|---|---|
| **Stations** | Station id, passenger-facing station name, and one or more zones. Boundary stations use more than one zone. |
| **Station groups** | Group id, purpose, and the draft station ids that belong to the group. |
| **Transport-network nodes** | Node id, selected farewise station, operational kind, and **In service**. A station may have more than one operational node. |
| **Service, transfer and pink-reader links** | The three link forms described below. |
| **Out-of-station interchanges** | OSI id, selected from/to stations, the list of device ids for each gateline in a link within one station, window seconds, graph weight, demonstrated station ids, directionality, route-demonstration eligibility, and **In service**. |

A **service edge** joins selected nodes and records its edge id, service group,
zones traversed, optional zone sequence, non-negative graph weight, tariff
attributes, directionality, and in-service state. A **transfer edge** records
its id, interchange name, selected nodes, weight, directionality, whether it
requires a tap, and in-service state.

A **pink reader location** records the reader id, its selected station, the
station it demonstrates, any transfer-edge ids on which it lies, and in-service
state. Create the referenced transfer edges before the pink-reader record.

## Check interchanges when upgrading from alpha.1

These steps apply to builds with two gateline device lists in **Out-of-station
interchanges**. Alpha.1 did not have these fields. A link between different
stations still works with both lists empty. A link within one station can
still load with empty lists, but it cannot match a journey until you identify
the two gatelines.

1. At each gateline, ask a Minecraft operator to read the id of every placed
   barrier or validator. In the same dimension, run
   `/data get block <x> <y> <z> deviceId` with the block’s coordinates.
   Copy the value without quotation marks. The **Configuration number** names
   a back-office record. The editor rejects known configuration numbers and
   incorrectly formatted ids. Check the coordinates carefully because the
   editor cannot verify that a block exists there.
2. Create a draft from the published snapshot. Open **Out-of-station
   interchanges** and select **Edit** on the link.
3. Under **Devices at the first gateline**, list the devices where passengers
   leave the station. Under **Devices at the second gateline**, list those
   where they re-enter. Include entry and exit barriers in each group.
   Enter one id per line and use each id on only one side.
4. Check **Directional** for travel from the first gateline to the second
   only. Leave it clear to allow the reverse trip too. Check **Window in
   seconds** and **In service**, then select **Save OSI link**.
5. Validate and publish the draft under a new snapshot id as described below.
   Once it is **Active**, check a journey between the two gatelines within the
   time window. Leaving and returning through the same gateline does not
   qualify for this interchange.

## Fare scales and base fares

The fare editors provide the following controls:

| Editor | Main controls |
|---|---|
| **Fare scales and rules** | Fare-scale id, name, and family; then rule id, selected scale, numeric priority, and required-any, required-all, and permitted tariff attributes. |
| **Fare table** | Zones, selected fare scale, discount id, `PEAK` or `OFF_PEAK`, and amount in pence. |
| **Station-pair fares** | Optional fare id, selected origin and destination, discount id, peak status, and amount in pence. |
| **Entry charges** | Selected station, discount id, peak status, charge pence, and threshold pence. |
| **No-entry/exit charges** | The same station, discount, peak, charge, and threshold fields for incomplete journeys. |

Fare-scale rules resolve a route's tariff attributes to a scale in priority
order. Keep discount identifiers consistent across fare-table, station-pair,
route-pricing, charge, cap, and surface-fare rows. The standard identifier is
`adult`; other identifiers must have the rows needed for the intended fares.

See [Fares](#concept-fares) for the passenger meaning of peak status, zones,
and fare types.

## Route generation and route-specific fares

**Route-generation policy** configures the graph-search bounds. The available
strategies are **Lowest weight**, **Bounded shortest paths**, and **Configured
bounds**. Set maximum alternatives, maximum weight ratio to the default,
maximum additional transfers, and maximum OSI links. The two checkboxes require
observable evidence for an alternative fare and collapse equivalent-fare
candidates.

Before publishing, check the standard adult off-peak fares without a
Travelcard for pairs that use generated routes. Among paths that need no
route evidence, find the lowest weight. Multiply it by the maximum weight
ratio and round up. Only paths within that limit and needing no evidence
compete on price. For example, a lowest weight of 3 and a ratio of 2
allow weights up to 6.

The cheapest available fare among those paths sets the default for every
discount and peak period. A station-pair override prices them equally.
**Lowest weight** breaks price ties and applies when no eligible path has
a price or all paths need evidence. The weight limit for alternatives
uses the chosen default as its starting point. Check the other fares for
the chosen route separately.

Use the explicit route catalogues as follows:

1. Under **Route descriptions**, enter a route id, optional operator code,
   passenger description, display priority, and whether it is the default
   route.
2. Under **Route candidates**, enter a candidate id; select origin,
   destination, and route description; choose `DEFAULT` or `ALTERNATIVE`; and
   set description, zones, optional zone sequence and low/high zones, optional
   fare scale, tariff attributes, path signature, and catalogue source
   (`OPERATOR_TABLE`, `GENERATED`, or `MANUAL`). For an `ALTERNATIVE`, enter the
   complete set of en-route stations; it must include the origin, destination,
   and any initial evidence station. An optional initial evidence station can
   be paired with **OSI**, **Continuation entry as OSI**, or **Pink reader**.
3. Select **Evidence** beside a candidate to create or rename evidence groups.
   A new group includes an initial station and one or more OSI, continuation-
   entry-as-OSI, or pink-reader methods. Add or edit requirements by selecting
   a group and station, selecting its evidence methods, and marking whether the
   evidence is required rather than recorded only.
4. Under **Route pricing**, select the candidate, discount, and peak status.
   Choose `FARE_TABLE_REFERENCE` and supply a fare scale and zones, or choose
   `FIXED_AMOUNT_OVERRIDE` and supply the amount in pence. **Fare source** is an
   optional provenance label. A pricing row for an alternative with any
   pink-reader-capable evidence group requires the corresponding default fare
   and must not exceed it; a row that lacks that default or is dearer is
   rejected.

The draft validator enforces route-catalogue constraints, including the default
route, reasonableness, evidence, pricing, and references. The preview on the
draft page reports counts for descriptions, candidates, pricing rows, ordered
pairs, default, alternative, and generated candidates, followed by any route
warnings.

See [Journeys and route demonstration](#concept-journeys) for how OSI and pink-
reader evidence is observed on a card.

## Caps

Create **Cap identities and applicability** before referring to them from **Cap
levels**. An identity rule contains:

- cap identity id, `RAILWAY_DAY` or `RAILWAY_WEEK`, and whether it is zonal;
- rule id and, for a date-specific rule, override date and reason;
- eligible journeys in `KIND:ZONE_CONDITION` form, where kind is `RAIL`, `BUS`,
  or `TRAM`, and the condition is `ANY` or `CAP_HAS_ZONES`;
- one or more calendar selectors: `ANY`, `PUBLIC_HOLIDAY`, `SATURDAY`, `SUNDAY`,
  or `WEEKDAY_NON_PUBLIC_HOLIDAY`;
- start and end railway times, such as `04:30` and `04:30_NEXT_DAY`;
- one or more fare peak statuses: `ANY`, `PEAK`, or `OFF_PEAK`;
- optional origin station ids or station-group ids, and an optional rule reason.

Comma-separate fields that accept more than one value. A date override creates
or updates the rule under that date; leaving the override blank updates the
ordinary applicability rules. The configured table permits deletion of a
single rule or the whole identity after selecting **Confirm deletion**.

Under **Cap levels**, select the cap identity, enter zones for a zonal identity,
enter the discount entitlement, and enter the amount in pence. A non-zonal
identity uses no zone set.

See [Caps](#concept-caps) for how applicability windows and cap levels affect a
passenger's accumulation.

## Maximum journey times

**Maximum journey time policy** sets the general timing protocol: profile,
base chunk seconds, weekday-daytime extra seconds, evening/Saturday and
Sunday/public-holiday multipliers, rounding interval, dual-zoned-station extra
chunks, route and zonal-chunk checkboxes, beyond-zone-9 strategy, and minimum
allowance seconds.

Use **Maximum journey time extra chunks** to add a non-negative chunk count for
an ordered origin/destination pair. Use **Maximum journey time overrides** to
set an exact non-negative duration in seconds for an ordered pair and one of
`WEEKDAY_DAYTIME`, `WEEKDAY_EVENING_SATURDAY`, or
`SUNDAY_PUBLIC_HOLIDAY`. Both forms accept an optional reason and replace the
row with the same key.

## Bus, tram, and calendar data

Under **Bus and tram fares**, first set the non-negative **Hopper window
seconds** and the **Tram-eligible Travelcard zones**. Then create a fare by
selecting `BUS` or `TRAM`, entering the discount id, and entering the amount in
pence.

Under **Public holidays**, select a date and choose **Add public holiday**. The
date then participates in cap and maximum-journey-time calendar rules. A
duplicate date is represented once.

Bus-route and tram-stop catalogues are outside the fare snapshot and are
described in [Devices, bus and tram, and gateline linkages](#surface-admin-devices-gateline).

## Publish a draft

Before publishing, return to the draft page and check that **Validation** says
**Draft validates** and that the route-catalogue preview is plausible.

1. Under **Publish draft**, enter a unique **Target snapshot id**.
2. Enter the date in the **Valid from** field.
3. Select **Publish snapshot**.

Publishing substitutes those two values into the draft, runs strict
whole-snapshot and route validation, and rejects every defect it can report.
An id that already belongs to a published snapshot is rejected; choose a new
version id rather than replacing that snapshot through the draft workflow.
On success, the new immutable snapshot appears on **Fare data**. The draft is
retained and its target metadata is updated; later draft edits still do not
alter the published copy.

A snapshot applicable to the current railway date may become active
immediately. A future-dated snapshot remains inactive until its date is
applicable. Public fare information may show transition-period values around a
change; see [Fare transitions](#concept-transition-fares).

## Withdraw a future snapshot

Only a snapshot whose validity date is after the current railway date has a
**Withdraw** link. Select it, review **Confirm Withdrawal**, and select
**Withdraw** again. The snapshot is removed before it can become active.

An active or past snapshot cannot be withdrawn through this operation.

## Current limitations

The browser has no delete-draft control. The former complete-snapshot JSON
editor is not present; structured editors are the normal authoring path, while
strict configuration-bundle import remains the supported confirmed operation
for replacing whole configuration sections, including the fare-data catalogue.
