---
id: surface-inworld-card-and-barriers
title: Using a Nautilus Card in the world
part: using
order: 40
---

A Nautilus Card is an in-game item that you present to barriers and validators.
The card number links the item to its stored balance, entitlements, journey, and
cap progress.

## Before you travel

You need an issued Nautilus Card and validation devices configured for the
stations or services you intend to use. You can obtain a card from a
[Passenger Operated Machine](#surface-inworld-pom).

Hover over the card in your inventory. An issued item shows **Card** followed by
its number; **Unissued Nautilus Card** cannot be used for travel. The tooltip does
not show the balance or journey state. Present the issued card to a POM or open
the [customer card pages](#surface-customer-card) to inspect those details.

## Touch in

1. Put the issued Nautilus Card in your main hand.
2. Use an **Entry Barrier** at the start station. At a station without gates,
   use a **Standalone Validator** while no rail journey is open.
3. Read the message shown after the tap and listen for the device cue.
4. When an entry barrier accepts the tap, pass through while the gate is open.

An accepted station touch-in shows **Enter £X.XX**, where the amount is your
balance *before* the entry charge, not the charge or the balance left after it.
It plays the success cue and opens an entry barrier until you pass through, or
until the configured timeout (20 seconds by default). The touch starts the
journey and applies the entry charge or covered-zone treatment described in
[journeys and interchanges](#concept-journeys).

## Touch out

1. Keep the same issued card in your main hand.
2. Use an **Exit Barrier** at the destination. At a station without gates, use a
   **Standalone Validator** while a rail journey is open.
3. Check for **Exit £X.XY (£Z.ZZ)**, or **Exit** for Travelcard-covered
   travel, and pass through an opened exit barrier.

The touch settles the journey against its applicable fare, route evidence,
Travelcards, and caps. In the exit message, the first amount is the balance
*after* the touch and the amount in parentheses is the fare for the whole
journey, not just the balance adjustment at that touch. A standalone validator
has no gate to open; its message and sound carry the same accepted or rejected
meaning.

Each interaction returns exactly one result code: zero means accepted and any
other code means rejected. At stations and tram stops you see a message instead
of the bare code.

## Other reader modes

Present the card to a pink, continuation, bus, or tram reader in the same way.
What the touch records depends on the mode selected for that placed device and
the journey already held on the card. See [barriers, validators and
machines](#concept-devices) for the purpose of each mode and
[demonstrating a route](#concept-journeys) for pink and interchange evidence.

An accepted pink-reader route demonstration shows **Enter Interchange**.
An accepted tram touch shows **Board Tram £X.XY (£Z.ZZ)**: the balance after the
touch and the fare for the whole journey. A valid Travelcard covering the
station or tram stop removes the amounts, leaving **Enter**, **Exit**, or
**Board Tram**. Bus readers still show **Result 0** for an accepted touch.

## If a tap is rejected

A rejected station or tram interaction shows **Seek assistance AA**, where AA
is the rejection code. **Please Top Up** appears on a second line if the balance
is insufficient; **Card Already Used** appears for a rejected repeat tap. The
failure cue plays and a barrier stays closed. A bus reader instead shows a
non-zero **Result** code, possibly with a short reason. Check that:

- the card tooltip shows an issued card number;
- the device is the appropriate entry, exit, or service reader for the journey;
- the card has sufficient balance where a charge is required; and
- you have not repeated the same presentation too quickly.

An unconfigured station or tram reader shows **Seek assistance** with its code;
an unconfigured bus reader may show **DEVICE CFG**. A passenger cannot repair
either from the card. Give the device location and displayed message to the
server operator.

Using a block without a Nautilus Card does not create a Nautilus result. Present
only one issued card and wait before retrying a rejected repeat presentation.

Whether a device accepts Nautilus is an administrator-controlled setting.