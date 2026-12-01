---
id: concept-fares
title: How single fares work
part: understanding
order: 20
---

A single fare is the amount charged for one rail-type journey — from the moment
you touch in to the moment your journey is closed. Two things decide it: **which
zones your journey passes through**, and **whether it is a peak or an off-peak
journey**.

## Zones

Every farewise station belongs to a zone, or sits on the boundary of two. A
single fare depends on the **set of zones the routing traverses** — in practice
the span from its lowest zone to its highest zone — looked up in the fare table,
or taken from a specific station-pair fare. **Both bounds matter:** the fare is
fixed by that whole span, not by the top zone alone, so two journeys that reach
the same outer zone across different zones need not cost the same (a Zones 1–3
journey and a Zones 2–3 journey differ). This is unlike a [cap](#concept-caps),
which keeps only the single highest zone you have reached.

Which routing applies is fixed by the evidence for your journey — your origin,
your destination, your out-of-station interchanges, and any route you have
demonstrated. If none of these points to a cheaper or dearer routing, the
standard ("default") routing between your start and end stations is used.

## Peak and off-peak

Rail fares are usually higher at the busiest times of the weekday. A journey is a
**peak** journey if it begins during either peak window on a Monday to Friday
that is not a public holiday:

- **Morning peak:** 06:35 to 09:27
- **Evening peak:** 16:05 to 18:57

Any other time — including the whole of every weekend and every public holiday —
is **off-peak**.

There is one exception: the evening peak does **not** apply to a journey
travelling **into Zone 1**. A journey heading into the centre in the evening is
treated as off-peak whatever the clock says.

What fixes whether your journey is peak or off-peak is the **time you first
touched in** — not the time you touch out. A journey that starts at 09:20 and
ends at 10:10 is a peak journey throughout, because it began inside the morning
window.

The times above are the exact figures the system uses; published guides may
show rounded times.

## What you actually pay

- Touch in at the start; the system notes the time and place.
- Touch out at the end; the system resolves the applicable routing and the zones
  it traverses, applies the peak or off-peak fare, and charges it.
- If your day's travel would cost more than a [cap](#concept-caps), you are
  charged only up to the cap.
- If you never touch out, the journey is treated as
  [incomplete](#concept-journeys) and a maximum fare applies until it is
  resolved.
