---
id: concept-devices
title: Barriers, validators and machines
part: understanding
order: 60
---

You interact with the system by presenting your card to devices. Each kind of
device does a particular job, and knowing which is which explains why a tap does
what it does.

## The devices

- **Entry barrier** — touch in to start a journey.
- **Exit barrier** — touch out to end a journey and settle the fare.
- **Standalone validator** — a reader with no gate, used where there is no
  barrier; it can touch you in or out depending on your card's state.
- **Pink reader** — a validator used to [demonstrate a route](#concept-journeys).
  If you are already on a journey, touching it records that you passed through,
  without ending the journey; it can never be used to touch *out*. If you are not
  on a journey, touching it starts one, exactly like a normal touch-in.
- **Continuation-entry barrier** — while you are on a journey, it records that you
  passed through without opening a new journey; if you are not on a journey, it
  touches you in normally. A **continuation-exit validator** in a gateline is the
  counterpart: a touch-out on an active journey there keeps the journey active
  rather than closing it. Together these let one journey pass through several
  gatelines within a station (see [journeys](#concept-journeys)); they do not let
  you leave and re-enter on the same journey.
- **Bus and tram reader** — a reader on a bus or at a tram stop; you touch in
  once for a flat fare.

A pink reader starts a journey when none is active, and otherwise records that
you passed it.

## Why a tap is accepted or rejected

- A tap is **accepted** when it makes sense for your card's current state — an
  entry when you are not on a journey, an exit when you are.
- A tap may be **rejected** to stop accidental double-charging: presenting the
  same card twice in quick succession — at an entry or exit barrier of the same
  farewise station in the same direction, or at the same tram stop — is refused
  (within a few minutes at rail barriers, within about half an hour at a tram
  stop). Continuation taps are not treated as repeats.
- A tap is **rejected** if your balance is too low to travel, unless a one-off
  allowance applies.

## The ticket machine (POM)

The **Passenger Operated Machine (POM)** in the world lets you top up your card
and see its state without going to the web. It is the in-world counterpart of the
[customer pages](#surface-customer-card).

## Why a barrier charge can differ from a quote

Barriers and the [fare finder](#surface-fare-finder) read the **same** fare data,
so the candidate fares for a journey are the same on both. But the amount a
barrier actually **debits** can differ from a quote, for two distinct reasons.
First, the route you have [demonstrated](#concept-journeys) decides *which* of the
displayed routing candidates applies to your journey — and a demonstrated route
can be dearer as well as cheaper than the standard one, where the operator has
set it that way. Second, your card then applies things the anonymous finder does
not know about — any [Travelcards](#concept-travelcards) you hold and your daily
and weekly [caps](#concept-caps) — which can only reduce what you finally pay. The
finder displays every candidate for a journey; your card selects the one your
evidence supports and settles it against your entitlements and limits.
