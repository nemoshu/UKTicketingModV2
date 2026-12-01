---
id: surface-admin-devices-gateline
title: Devices, bus and tram, and gateline linkages
part: using
order: 80
---

The administrator catalogues define the records used by managed validation
devices. Configure bus routes and tram stops before referring to them from a
device or gateline linkage.

## Configure bus routes

1. From **Admin Back-office**, select **Bus routes**.
2. Under **Create or update route**, enter a **Route id**. It may contain
   letters, numbers, dots, underscores, and hyphens.
3. Enter a passenger-facing **Display name**, or leave it blank to use the id.
4. Select **Available** to mark the route available in the catalogue.
5. Select **Save route**.

The configured table shows each id, display name, and availability. Submitting
an existing route id updates that record. To remove a route, select **Delete**,
review the separate confirmation page, and select **Delete** again. A route
referenced by a validation device cannot be deleted until that reference is
changed or removed.

## Configure tram stops

1. From **Admin Back-office**, select **Tram stops**.
2. Enter a **Stop id** using the same identifier characters as a bus route.
3. Enter a display name, or leave it blank to use the stop id.
4. Select the stop's **Farewise station id** from the current published fare
   data.
5. Select **Available** to mark the stop available in the catalogue, then
   select **Save stop**.

Submitting an existing stop id updates that record. **Delete** opens a separate
confirmation page. A stop cannot be deleted while a tram validation device or
gateline linkage refers to it.

Published farewise stations are maintained through the structured fare-data
workflow described in [Fare data](#surface-admin-fare-data).

## Create or update a validation-device record

1. From **Admin Back-office**, select **Validation devices**.
2. Enter a **Configuration number** containing letters, numbers, dots,
   underscores, or hyphens. This is the number entered when the placed device
   is bound in-world.
3. Select the physical **Form** and its compatible **Operational mode**.
4. Optionally enter a **Display label**.
5. Supply the location and context required for the selected mode.
6. Leave **Accept Nautilus** selected for a Nautilus device, or clear it to make
   the configuration accept no Nautilus medium.
7. Select **Save configuration**.

The allowed form and mode combinations are:

| Form | Operational modes |
|---|---|
| Entry barrier | Standard entry; Continuation entry |
| Exit barrier | Standard exit |
| Standalone validator | Standard bidirectional; Continuation exit; Pink route only; Tram |
| Bus reader | Bus |

An incompatible pair is rejected. The form must also match the in-world block
form when the configuration number is bound.

For a rail mode, select a farewise station under **Station id**. For **Tram**,
select the configured tram stop in that field. For **Bus**, leave Station id
blank and supply all four bus fields: **Bus id**, a configured **Bus route**,
**Driver session id**, and **Farewise journey id**. Bus fields on a non-bus
configuration are rejected.

Submitting an existing configuration number replaces its saved fields. A
bound in-world device resolves this authoritative record again at interaction
time, so a saved update governs its next tap. See [Placing and configuring a
validation device](#surface-inworld-device-config) for binding.

The configured table shows form, mode, effective device class, location, and
accepted medium. Select **Delete** and confirm separately to remove a record.
A placed device still bearing the deleted number then has no authoritative
record and fails closed until it is rebound or configured locally.

Form and mode are configurable properties; they are not fixed solely by
placement.

## Configure gateline linkages

From **Admin Back-office**, select **Gateline linkages**. These records pair a
farewise rail station with a configured tram stop.

To create a linkage:

1. Enter a new **Linkage id**.
2. Select the **Rail station id** and **Tram stop**.
3. Select **Enabled** when the linkage is to operate.
4. Select **Create**.

An id already in use is rejected. Use **Edit** on the configured row to change
its rail station, tram stop, or enabled state; the linkage id itself stays
fixed. Use **Delete** and the separate confirmation page to remove it.

Under **Exit absorption**, enter the **In-gateline exit absorption window** as
a whole number of seconds and select **Save**. Zero is permitted; negative and
non-whole values are rejected.

## Correct a rejected form

Rejected catalogue submissions list the defects found and preserve the entered
values for correction. Missing referenced records, incompatible device modes,
and deletion of a referenced bus route or tram stop are reported without
changing the existing configuration.
