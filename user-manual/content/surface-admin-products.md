---
id: surface-admin-products
title: Travelcard products and concession classes
part: using
order: 90
---

The product catalogues control which Travelcards and concession classes can be
selected for issue. Marking a record unavailable keeps it in the catalogue but
removes it from issue choices.

## Create or update a Travelcard product

1. From **Admin Back-office**, select **Travelcard products**.
2. Enter a stable **Product id** and a passenger-facing **Display name**. A
   blank display name falls back to the product id.
3. Enter **Zones** as an increasing range such as `1-2`, or as a list such as
   `1, 2, 3`. Coverage must contain at least two adjacent zones and contain no
   gap.
4. Enter the **Fare** in pounds, for example `45.00`.
5. Enter **Validity days** as a positive whole number.
6. Select **Available** when customers and POM users may choose the product.
7. Select **Save product**.

The configured table shows the id and name, zones, fare, validity, and current
availability. Submitting an existing product id updates that record. Invalid
zones, a zero or negative fare, or non-positive validity are rejected with the
entered values preserved.

To remove a product, select **Delete**, review the separate confirmation page,
then select **Delete** again. Making a product unavailable is preferable
when it should remain recorded but no longer be offered for a new purchase.

## Create or update a concession class

1. From **Admin Back-office**, select **Concession classes**.
2. Enter a stable **Class id** and a passenger-facing **Display name**. A blank
   display name falls back to the class id.
3. Select a **Discount entitlement** from the current published fare data.
4. For a time-bounded concession, enter **Validity days** as a positive whole
   number. Leave it blank for no expiry.
5. Select **Available** when administrators may issue the class to a card.
6. Select **Save class**.

Submitting an existing class id updates that record. A discount identifier not
present in the published fare data is rejected. The availability setting also
controls whether the class appears in the per-card **Queue concession update**
form.

The standard **Adult** row is always present as the absence of a concession. It
cannot be edited or deleted and is not stored as a configured class.

To remove another class, select **Delete** and confirm on the separate page.
Making a class unavailable retains its definition while preventing a new issue
through the card-administration form.

Applying a class to a card is described in
[Cards and customer accounts](#surface-admin-cards-customers).

## Correct a rejected form

When a product or class is rejected, the page lists the defects it detected and
keeps the submitted values for correction. Check every listed defect before
selecting **Save** again.
