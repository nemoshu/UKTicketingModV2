---
id: surface-inworld-device-config
title: Placing and configuring validation devices
part: using
order: 60
---

Validation-device blocks have a fixed physical form and a configurable
operational mode. The available forms are **Entry Barrier**, **Exit Barrier**,
**Standalone Validator**, and **Bus Reader**. Configuration requires Minecraft
operator permission level 2. This is server-command authority, not a ticketing
web login; see [Minecraft operator permission](#surface-admin-accounts).

For normal managed operation, first create the matching validation-device
record in the [administrator back-office](#surface-admin-devices-gateline), then
bind the placed block to that record by its configuration number.

Changing firmware settings requires Minecraft operator permission level 2.

## Place and open a device

1. Place the block for the required physical form. Its facing follows the
   placing player.
2. While holding Sneak, use the placed block. You can instead use it with an
   empty hand; either gesture opens device configuration.
3. Confirm that the **Configuration** screen shows the expected **Form**.

The form cannot be changed in this screen. Place a different block if an entry
barrier, exit barrier, standalone validator, or bus reader is required. A player
without operator permission cannot open the configuration screen and receives
**Device configuration requires operator permission level 2**.

## Bind to a back-office record

1. In the administrator back-office, create a validation-device record whose
   form matches the placed block and note its configuration number.
2. Open the placed block's configuration using either gesture described above.
3. Enter that exact value in **Configuration** and select **Save**.
4. Check for **Device bound to configuration _number_**.

A nonblank configuration number is always a bind or rebind request. The server
resolves the existing back-office record, confirms that its form matches the
block, and applies its mode, station, label, Nautilus acceptance, and bus context.
Values typed into the other fields do not edit or replace the authoritative
record while a number is present.

An unknown number is rejected as **Configuration number is not recognised**. A
record for a different form is rejected as **Configuration number is not valid
for this device form**. Either rejection leaves both the placed block and the
back-office record unchanged.

Edit a bound record through the administrator back-office. The placed device
resolves the current record at tap time, so later web changes take effect
without replacing the block. Sneak-using the device also refreshes the displayed
fields from the bound record.

If the bound record is later missing or incompatible, the reader fails closed;
passenger use reports a device-configuration rejection rather than processing
against stale local values.

## Configure an unbound device locally

Local configuration is available as an operator fallback. Clear
**Configuration** completely before saving; otherwise Save remains a binding
request and ignores local edits.

1. Leave **Configuration** blank.
2. Select **Mode**. The button cycles only through modes allowed for the placed
   form:
   - entry barrier: **Standard entry** or **Continuation entry**;
   - exit barrier: **Standard exit**;
   - standalone validator: **Standard bidirectional**, **Continuation exit**,
     **Pink route only**, or **Tram**;
   - bus reader: **Bus**.
3. For a rail or tram form, enter the stable published farewise-station or tram-
   stop identifier under **Station**.
4. Enter an optional passenger-facing **Label**.
5. Toggle **Nautilus accepted** or **Nautilus blocked**.
6. For a bus reader, complete all four bus fields: **Bus**, **Route**,
   **Driver**, and **Journey**. Obtain the stable route identifier from the
   administrator surface-transport catalogue. Leave all four blank on forms
   that do not use a bus journey context.
7. Select **Save** and check for **Device configuration saved**.

Supplying only some bus-context fields is rejected with a message requiring
bus, route, driver-session, and farewise-journey identifiers. An unknown mode or
a mode not permitted for the block form is rejected. A rail/tram device without
a station, or a bus reader without a complete bus context, is not usable for
validation and fails closed until corrected.

## Return to managed binding

To replace local settings with managed configuration, enter a matching existing
configuration number and select **Save**. The authoritative web record replaces
the local mode and fields on the block; the binding action cannot mutate that
record.

To remove a binding, clear **Configuration**, set every required local field,
and save. A successful local save stores a blank binding number. There is no
separate unbind button.
