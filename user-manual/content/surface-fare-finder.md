---
id: surface-fare-finder
title: Finding fares and prices
part: using
order: 10
---

The public fare pages show rail singles, bus and tram fares, caps, and available
Travelcards without requiring an account or sign-in. Open **Check travel costs** at
`/fare-finder` and choose the tool you need.

## Find a single fare

1. From **Check travel costs**, select **Single Fare Finder**.
2. Under **From**, select the origin station. Each choice shows its station name
   and zone or boundary zones.
3. Under **To**, select the destination station in the same way.
4. Under **Passenger type**, select the applicable configured type. **Adult** is
   selected by default.
5. Select **Show Single Fares**.

The finder uses the fare data in force on the day of the query. It displays a
separate result for every returned route, identified as **Default routing** or
**Alternative routing**. Each result shows the route description, its peak and
off-peak prices and time bands, and any passage that must be demonstrated to
qualify for that route. See [how single fares work](#concept-fares) and
[demonstrating your route](#concept-journeys).

Open **Qualification metadata** only when you need the underlying operator data;
the passenger-readable route and qualification text appears above it.

Around a published price change, a route result may also contain **Transition
fares**. **From** identifies a forthcoming price and its start date; **Until**
identifies the price superseded on the query date. See
[fares around a price change](#concept-transition-fares).

If the selected ordered station pair has no configured candidate, the page says
**No single fare was found for this journey**. A missing selection is rejected
with a request to select an origin or destination. A submitted station or
passenger-type identifier that is no longer in the current choices is rejected
as not recognised rather than being reported as a fareless journey.

## Compare caps and Travelcards

1. From **Check travel costs**, select **Caps and Travelcard prices**.
2. Select the **Lowest zone** and **Highest zone** from zones 1 to 15.
3. Select your **Passenger type** and choose **Compare prices**.

The **Pay as you go caps** table shows the applicable all-day, off-peak and
weekly caps, with each cap's zones, price and eligible journeys. If an exact cap
is unavailable, the table shows the cheapest published cap of that kind that
covers all the selected zones, when one exists. Published future caps show
their start dates. See [how caps work](#concept-caps).

**Travelcards for these zones** lists the products on sale that match the
selected zones. If none match exactly, it shows the cheapest covering Travelcard
for each offered validity period. **All Travelcards on sale** lists the
configured available products without searching. See
[how Travelcards work](#concept-travelcards).

## Check bus and tram prices

From **Check travel costs**, select **Bus and tram fares**. The page lists
published bus singles, tram singles and the daily bus and tram cap for each
passenger type. It also shows the published Hopper time allowance and explains
which journeys count.

## What these pages do not use

The public finder does not read a Nautilus Card or customer account. A single-fare
result is therefore the uncapped fare for the selected passenger type; any
Travelcard held on a card, route evidence collected while travelling, and the
card's cap progress are applied when that card is actually used. The final debit
can consequently differ from one displayed route candidate.
