---
id: surface-admin-cards-customers
title: Cards and customer accounts
part: using
order: 100
---

Administrators can examine any issued Nautilus Card, inspect its recorded
history, and queue retained instructions for a refund, concession change, or
termination. Customer accounts can also be browsed to find their associated
cards.

## Open a card

1. From **Admin Back-office**, select **Cards**.
2. Enter the exact issued card number.
3. Select **Open card**.

An unknown number is rejected as **Card number is not recognised**. A recognised
card opens regardless of whether it is associated with a customer account.

The card page shows its balance, active or terminated status, current
concession, loaded Travelcards, pending retained instructions, and failed
retained instructions. Pending rows show the instruction type, value, and issue
time. Failed rows instead show the failure time and reason; a failed instruction
is no longer pending and did not alter the card.

## View card history

Select **View history** on the card page. Choose **Last eight weeks**, **Last
seven days**, or one of the seven previous railway weeks from **Period**, then
select **View**. Each range ends immediately before the current railway day, so
events from the railway day now in progress are not included.

Select a completed rail-journey summary row, or focus its journey summary and
press Enter or Space, to expand each recorded interaction in order. **Show all
charging details** expands every rail journey; the same button becomes **Hide
all charging details** while they are open. Bus journeys and other
single-interaction events remain ordinary rows and do not expand.

If the period has recorded refusals, **Refused taps** lists the time, device,
result code and reason for each one. Use the reason to distinguish missing
fare data from data that failed validation. **Unknown** means the record
does not establish the reason. Refusals are separate from journey totals.

## Queue a refund

1. Under **Refund**, enter a positive amount in pounds, such as `£2.50`, `2.50`,
   or `2`.
2. Select **Queue refund**.
3. Check **Pending retained instructions** for the refund and amount.

The form accepts whole pounds or one or two decimal places. Zero, negative
amounts, and other formats are rejected. Queueing the refund does not
immediately change the displayed card balance: the retained instruction is
applied when the card is next presented to a validation device.

## Queue a concession update

1. Under **Concession**, choose a class. **Adult** is always available; the
   other choices are concession classes currently configured as available.
2. Choose **Valid from**. The page initially offers today's London date.
3. Select **Queue concession update**.
4. Check **Pending retained instructions** for the concession update.

The selected class determines the discount entitlement and, where configured,
the duration. Selecting Adult queues the standard no-concession entitlement.
The card's displayed concession changes only after a validation device applies
the retained instruction.

## Queue termination

1. Under **Disable card**, select **Disable card**.
2. Review the warning that the card will be permanently disabled when next
   presented.
3. Select **Queue termination**.

A termination instruction appears under **Pending retained instructions**. The
card remains displayed as active until a validation device applies that
instruction; after application, the card is terminated and later validation
interactions are rejected.

Queueing a refund, concession update, or termination more than once creates
more than one retained instruction. Check the pending table before submitting
another operation.

These changes use Faster Universal Load instructions and are applied when the
card is next presented.

## Browse customer accounts

From **Admin Back-office**, select **Customers**. The table shows every customer
account's username, account id, active or disabled status, creation time, and
associated card numbers. Select an associated card number to open that card's
administrator page directly.

The customer list is read-only. This surface does not create, disable, reset,
or delete customer accounts, and it does not add or remove card associations.
Those customer-side operations that are currently available are described in
[Your customer account](#surface-customer-account).