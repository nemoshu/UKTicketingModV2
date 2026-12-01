---
id: surface-inworld-pom
title: Using the ticket machine
part: using
order: 50
---

The Passenger Operated Machine, or **POM**, is the in-world ticket machine. Use
the POM block to obtain a Nautilus Card or, with an issued card in your main hand,
to inspect and update that card directly.

## Set the machine's station

Before a machine issues a card or adds pre-pay value, a Minecraft operator with
permission level 2 must bind it to a published rail station. At the machine's
coordinates, run `/ukticketing pom-station <x> <y> <z> <station-id>`. The command
checks the station against the published station catalogue and confirms the
binding. It is stored with that machine and survives a world restart.

An unbound machine refuses issuance and top-up before changing a card. Balance,
history and the other existing operations remain available. Station binding is
an operator setting, not a passenger choice. Customer web history uses the
recorded station name for **Topped up, Station** entries.

For disposable testing, `/ukticketing test-card <station-id> [balancePence]`
also requires an explicit station. It defaults to 5000 pence when the balance
is omitted. The test command still requires creative mode or operator permission.

## Obtain a Nautilus Card

1. Use a placed **Passenger Operated Machine** without an issued Nautilus Card in
   your main hand.
2. Select **Purchase Nautilus**.
3. Under **Opening balance**, select one of **£5.00**, **£10.00**, **£15.00**,
   **£20.00**, **£30.00**, **£50.00**, **£60.00**, or **£85.00**.
4. Find the issued Nautilus Card in your inventory. If the inventory was full, the
   machine drops the card beside the player instead.

The success message identifies the selected opening balance. Hover over the new
item to see its unique card number. Put it in your main hand and reopen the POM
to reach the card screen.

## Check the balance and top up

1. Put one issued Nautilus Card in your main hand before opening the POM.
2. Use the POM. The **Nautilus Card** screen shows the current **Balance**.
3. To top up, select one of the eight displayed preset amounts.
4. Check the success message and refreshed balance before closing the screen.

POM top-ups are written directly to the presented card. They do not appear as a
pending back-office instruction and do not need a later barrier tap to take
effect. Only the displayed preset amounts are available; the ordinary top-up
screen has no custom-amount field.

If the card leaves the main hand or its stored state cannot be found, the action
is refused with a message asking for one issued Nautilus Card in the main hand.

## View recent history

With the issued card in your main hand, select **History**. The table lists
recent entries most recent first, with **Date**, **Time**, **Journey / Action**,
**Charge**, and **Balance** columns. A completed rail journey is presented as a
journey rather than as separate touch-in and touch-out rows. When an action is
shortened to fit the compact table, hover over it to read the complete action
in a tooltip. Select **Back** to return to the Nautilus Card screen.

A **\*** marker beside the journey means that a cap reduced its charge. The
**\* Capped** key remains below the table, and the row's tooltip explains the
marker. Partly capped and fully capped journeys can both carry it; a free Hopper
journey or a journey covered entirely by a Travelcard does not receive the marker
just because its charge is zero.

The compact POM history may omit route-demonstration touches and older records;
use the [customer card history](#surface-customer-card) for selectable periods
and expandable charging details.

## Load a Travelcard

1. Present the issued card and select **Travelcards**.
2. Review each configured product's name, price, covered zones, and validity in
   days. Use **<** and **>** when more than four products are available.
3. Select the required product.
4. Check the confirmation, including its zones and end date.

The POM loads the product directly with a start date of the current London civil
date. It does not offer a different start date. If no product is available, the
screen shows **No Travelcards**. A product that would make all Travelcard zones
on the card non-contiguous is refused and is not loaded. See
[Travelcards](#concept-travelcards) for coverage rules.

## Advanced operator options

**Advanced Options** is visible with or without a card, but continuing requires
Minecraft operator permission level 2. This is separate from a ticketing web
administrator account; see
[Minecraft operator permission](#surface-admin-accounts). After authorisation,
an operator can:

- select **Issue Refund**, enter a positive pounds-and-pence amount, and apply a
  refund no greater than the presented card's balance; or
- select **Set Concession** and choose an available configured concession class.

Both operations require an issued Nautilus Card in the main hand and update it
directly. A refund greater than the balance, an invalid amount, or a user without
operator permission receives a failure message and no card change.

POM administrative operations require Minecraft operator permission level 2
and are limited to refunds and configured concession classes.