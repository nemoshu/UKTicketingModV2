---
id: surface-fare-finder
title: Finding fares and prices
part: using
order: 10
---

The public fare pages show single fares, cap prices, and available Travelcard
products without requiring an account or sign-in. Open **Find Fares** at
`/fare-finder` and choose the tool you need.

## Find a single fare

1. From **Find Fares**, select **Single Fare Finder**.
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

## Find cap prices

1. Return to **Find Fares** and select **Cap Prices**.
2. Under **Cap type**, select **Rail cap** for zonal daily or weekly caps, or
   **Bus and tram cap** for the non-zonal bus and tram cap.
3. For a rail cap, select the **Lowest zone** and **Highest zone** from zones 1
   to 15. The page hides these choices when **Bus and tram cap** is selected.
4. Select the **Passenger type**; Adult is the default.
5. Select **Show Cap Prices**.

Every configured result appears in the **Pay as you go caps** table with its cap
name, price, and applicability window. A zonal query can return all-day,
off-peak, and weekly rows where those cap levels are configured. A bus-and-tram
query can return the bus and tram cap. See [how caps work](#concept-caps).

A rail query whose highest zone is below its lowest zone is rejected. If the
selected zone span and passenger type have no applicable configured cap
candidate, the page says
**No cap price was found for this zone configuration**.

## View Travelcard prices

Return to **Find Fares** and select **Travelcard Prices**. No further input is
required. The **Available Travelcards** table lists each available configured
product with its name, price, covered zones, and validity in days. Products that
the operator has marked unavailable do not appear. If none are available, the
page says so. See [how Travelcards work](#concept-travelcards).

## What these pages do not use

The public finder does not read a Nautilus Card or customer account. A single-fare
result is therefore the uncapped fare for the selected passenger type; any
Travelcard held on a card, route evidence collected while travelling, and the
card's cap progress are applied when that card is actually used. The final debit
can consequently differ from one displayed route candidate.
