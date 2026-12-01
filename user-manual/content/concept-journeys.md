---
id: concept-journeys
title: Journeys and interchanges
part: understanding
order: 50
---

A **journey** begins when you touch in and ends when your journey is closed —
normally by touching out. Understanding a few special cases explains most of what
you will see on your history.

## Touching in and out

- **Touch in** at the start. The system takes an entry charge up front — think of
  it as a deposit against the eventual fare.
- **Touch out** at the end. The system works out the actual
  [single fare](#concept-fares), and refunds the difference between the deposit
  and the fare. If the fare is less than the deposit, you get money back; the net
  effect is that you pay the real fare.

## Interchanges between stations

Sometimes you leave one station and enter another nearby to continue the same
trip. This is an **out-of-station interchange (OSI)**. When two stations are
configured as an interchange and you move between them within the allowed time,
the system treats your travel as one continuing journey rather than two, so you
are not charged as if you had started again.

## Continuation entry and exit

Some devices are set up so that touching them **continues** a journey rather
than starting or ending one. A **continuation-entry** barrier records that you
passed through without opening a new journey. A **continuation-exit** validator
sits in a gateline and processes a touch-out on an active journey as a
*continuation*: the usual touch-out charge is worked out, but your journey stays
active instead of closing. Together these let a single journey pass through
several gatelines within a station.

A continuation-exit validator does **not** let you leave the station and come
back on the same journey. If you actually leave and then re-enter, the re-entry
is processed as an ordinary tap, not as a continuation.

At a continuation exit the touch-out charge applies, but the journey remains
active.

## Same-station exit

If you touch in and then touch out at the **same station** — changing your mind,
say — what happens depends on how long you were inside:

- **Under two minutes:** no additional amount is charged at the exit; the entry
  deposit you paid on the way in stays held and your journey stays open, as
  though you had not left. What happens to that held deposit is decided by your
  next tap: if you touch in again **within 45 minutes**, the deposit is refunded
  in full and a fresh entry charge is taken for the new station; if no qualifying
  tap follows within 45 minutes, the held deposit stands as the journey's final
  cost. (A qualifying out-of-station interchange is handled as an interchange
  instead.)
- **Between two and thirty minutes:** you are charged the minimum fare for that
  station (the single-zone fare for the zone it sits in), subject to any cap.
- **More than thirty minutes:** the maximum-journey-time rules are evaluated; the
  journey becomes [incomplete](#concept-journeys) only if it has run longer than
  the maximum time allowed for it.

## If you forget to touch out

A journey with no touch-out is **incomplete**. The system cannot tell where you
went, so it holds the deposit as a maximum fare. There is no timer that closes
the journey the instant a time limit passes: instead, the **next time you tap**,
the system checks how long the open journey has run, and if it has exceeded the
maximum journey time it closes that journey with the deposit standing as its
cost, then processes your new tap as if no prior journey existed. Depending on
the device, that new tap either starts a fresh journey or, at an exit barrier,
applies the incomplete-exit rules. Touching out normally avoids this.

A journey closes only at a tap; the maximum journey time is evaluated at that
tap.

## Demonstrating your route

Where two stations have more than one sensible route between them at different
fares, a cheaper route may require you to **demonstrate** that you actually took
it — by touching a [pink reader](#concept-devices) on the way, or by making a
recognised interchange. If you demonstrate the route and all of the route
evidence recorded for the journey is on that route, its fare applies. If the
required evidence is missing, or if a pink-reader touch, a continuation-entry
barrier, or a recognised interchange records passage through a station away
from that route, the standard fare applies. Extra evidence recorded at a
station on the route does not undo the demonstrated fare.

A pink-reader touch never makes the journey dearer than the standard route.
Where an alternative route is dearer, it can be established only by its
configured non-pink evidence.

Demonstration is about passing **through** the right places, and the evidence
qualifies you for the fare of the **journey you are making** — from your start
station to your destination in that order. An interchange that is set up to work
both ways gives you the evidence whichever way you pass through it; one set up as
one-way only counts in its configured direction.