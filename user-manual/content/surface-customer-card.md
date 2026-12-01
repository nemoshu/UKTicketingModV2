---
id: surface-customer-card
title: Managing an associated card
part: using
order: 30
---

Open **Cards** from the signed-in customer back-office, find an associated card,
and select **Open**. The card page shows its balance, active or terminated
status, concession, loaded Travelcards, pending retained instructions, and
failed retained instructions.

You can reach only cards associated with the signed-in account. See
[your customer account](#surface-customer-account) for association.

## Queue a top-up

1. On the card page, select **Top up**.
2. Under **Amount**, choose **£5.00**, **£10.00**, **£20.00**, **£40.00**, or
   **£50.00**.
3. Select **Queue top-up**.
4. On the card page, confirm that a **Top-up** row appears under **Pending
   instructions** with the selected value and issue time.
5. Present the card to a barrier or validator to apply the instruction. Reopen
   the card page to see the increased balance and the instruction removed from
   the pending table.

A customer-web top-up is a Faster Universal Load instruction; unlike a direct
[ticket-machine top-up](#surface-inworld-pom), queuing it does not immediately
change the card balance. An amount outside the displayed choices is rejected as
unavailable. The customer pages do not provide a control to cancel a queued
instruction.

Top-ups are loaded through Faster Universal Load.

## Queue a Travelcard

1. On the card page, select **Travelcards**.
2. Under **Product**, choose an available configured product. Each choice shows
   its name, covered zones, price, and validity in days.
3. Under **Start date**, select the first date of validity. The current London
   date is supplied initially.
4. Select **Queue Travelcard**.
5. On the card page, confirm that a **Travelcard** row appears under
   **Pending instructions**, showing the zones and validity dates.
6. Present the card to a barrier or validator. After application, the product
   appears under **Travelcards** and no longer appears as pending.

Before accepting the request, the customer back-office checks the requested
zones together with every Travelcard already on the card and every Travelcard
load already pending. The combined zones must be contiguous. A conflicting
request stays on the Travelcards page, preserves the selected product and start
date, and explains that the zones must remain contiguous. An unavailable
product or invalid date is likewise rejected without queuing an instruction.

See [how Travelcards work](#concept-travelcards) for coverage and validity.

The product must match one configured by an administrator, and the card's
combined Travelcard coverage must be contiguous.

## If a queued Travelcard fails

A POM reads and updates only the Travelcards already on the presented card; it
does not consult pending customer-web instructions. The following sequence can
therefore occur:

1. a Travelcard is queued in the customer back-office;
2. before that instruction reaches a reader, a conflicting Travelcard is loaded
   directly at a POM; and
3. the next reader cannot apply the queued product without making the card's
   combined zones non-contiguous.

In the current implementation, the reader leaves the queued product unapplied,
records a terminal failure, and continues the otherwise valid card interaction.
On the customer card page, the row moves from **Pending instructions** to
**Failed instructions**. The table identifies the product value, failure time,
and reason: **Travelcard zones would not be contiguous with products already on
the card.**

This terminal disposition is the current implementation choice, not a claim
that operators must handle every failed load this way. It does not retry
automatically. While the conflicting Travelcard remains on the card, attempting
to queue the failed product again is correctly refused by the same contiguous-
coverage check.

## Read journey history

1. On the card page, select **History**.
2. Under **Date range**, select **Last seven days**, a Monday-Sunday week shown
   as **dd/mm/yyyy-dd/mm/yyyy**, or **Custom date range**. For a custom range,
   choose **From** and **To** railway dates, both within the last eight weeks
   and before the current railway day. Select **View** to apply the choice.
3. Read the most recent entries first under **Date / Time**, **Journey / Action**,
   **Charge**, and **Balance**.
4. Select a framed journey row, or focus it and press Enter or Space, to show
   its individual charging interactions.
5. Use **Show all charging detail** above or below the table to expand every
   framed journey, and **Hide all charging detail** to collapse them again.
   Both controls stay in sync. Expanded interactions are also most recent first.

Look for an indented row with **Capped** when a cap reduced the journey charge, including a partially
reduced charge. **Travelcard extension** identifies a positive charge for travel
outside your Travelcard zones. A free journey caused only by Hopper or Travelcard
coverage does not have a capped label.

Each displayed day's heading includes an amount followed by **daily total** in
the charge column. This adds journey charges, not top-ups or standalone refunds;
a day with only a top-up shows zero. Day headings use full names, for example
**Wednesday, 17 June 2026**. A rail journey is grouped under the railway
day of its original touch-in, including when it finishes after midnight or after
the next 04:30 boundary. Expanding its details does not count it a second time.

The eight-week and seven-day ranges end immediately before the current railway
day. A selected journey retains its linked charging details even when a part
falls outside the selected interval. A railway
day begins at 04:30 Europe/London. If no records fall in the selected period,
the page says **No history is available for this period**.

The browser history preserves station display names and route-demonstration or
interchange detail that the compact POM history may omit.

A journey with no touch-out reads **Origin to [No touch-out]**, with **????**
as its end time. A recorded cancellation appears as **Previous touch in
cancelled, Location**, with its credit and resulting balance, separately from
the new journey charge. A collected online top-up reads **Topped-up on touch
in, Station**, or omits the location when it cannot be determined. A refund
collected from an administrator's retained instruction reads **Nautilus helpline
refund, Station**. These display labels do not create a customer refund route.