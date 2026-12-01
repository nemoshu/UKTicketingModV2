---
id: surface-customer-account
title: Your customer account
part: using
order: 20
---

The customer back-office lets you associate an issued Nautilus Card with your
account. Once associated, the card appears under **Cards** and its customer
operations become available to you.

## Before you begin

You need the web address of the mod's customer back-office. To associate a card,
you also need an issued Nautilus Card item. Hover over that item in your inventory
to see its tooltip, which reads **Card** followed by the card number. An
**Unissued Nautilus Card** has no number and cannot be associated.

## Create an account

1. Open **Customer Login** at `/customer/login`.
2. Select **Create customer account**.
3. Enter a username. It must contain 3 to 32 letters, numbers, dots,
   underscores, or hyphens.
4. Enter a password of at least eight characters.
5. Select **Register**.

Successful registration signs you in and opens **Customer Back-office**. If the
username is already registered, or either value does not meet the rules, the
registration page stays open and shows the reason.

## Sign in and out

On **Customer Login**, enter the username and password and select **Log in**. An
unrecognised username, a wrong password, and a disabled account all produce the
same rejection message without revealing which check failed.

After signing in, select **Cards** to manage associated cards. Use **Log out** on
the customer home or Cards page when finished; this ends the current browser
session and returns to Customer Login.

## Associate a card

1. Open **Cards** from the customer home.
2. In **Associate card**, enter the exact number shown in the issued card item's
   tooltip.
3. Select **Associate**.
4. Find the number under **Associated cards** and select **Open**.

The card number must already exist in the current world. An unknown number is
rejected as **Card number is not recognised**. Entering an already-associated
number leaves one association in the list rather than creating a duplicate.

Association grants this account access to the card's balance, history, top-up,
and Travelcard operations; it does not itself change the card or its balance.
Operations on a particular card are refused unless that card is associated with
the signed-in account.

Customer operations are limited to the cards associated with your account.

## Current account controls

The customer interface does not currently provide controls to remove a card
association, change or reset a password, or delete an account. Issuing a Nautilus
card is also an in-world ticket-machine operation, not a customer-web operation.
