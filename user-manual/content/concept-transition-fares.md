---
id: concept-transition-fares
title: Fares around a price change
part: understanding
order: 70
---

Fares change from time to time. When a change is confirmed but has not yet taken
effect, the [fare finder](#surface-fare-finder) shows you **both** the fare in
force now and the fare that is coming, so you are never surprised by a price you
could not have seen.

## What you see

- **Before the change takes effect** — while a new set of fares has been
  published for a future date, each result also shows the **forthcoming** value
  and the date it starts.
- **On the day the change takes effect** — each result also shows the value that
  **applied until that day**, and the date it stopped.

Either way, around a change you see the old price and the new price side by side,
with the dates that separate them.

## Why it works this way

Only fares that actually have a counterpart are shown twice — if a routing has no
matching fare under the other set, it simply shows the one that applies, with no
invented placeholder. The prices you are shown are always resolved from the fare
data the operator has published, so the manual and the machines agree with the
finder.
