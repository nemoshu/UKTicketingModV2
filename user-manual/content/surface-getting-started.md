---
id: surface-getting-started
title: Getting started
part: using
order: 5
---

Start in a new, disposable world before adding ticketing to an existing server.
Before changing versions or importing configuration, save and stop the game
or server. Back up the whole world and its ticketing data. Try the change on
a copy using the same Minecraft version. A configuration export leaves out
cards, customer accounts, journey history and unpublished fare drafts.

If your network has interchanges between two gatelines at the same station,
check [Fare data](#surface-admin-fare-data) before upgrading from alpha.1.
An old link can still load even when it no longer matches a journey.

## Choose an exact-version installation

Use the release's declared Minecraft version, Java runtime, Fabric Loader and
Fabric API together. Install the matching Fabric API and **one** matching
ticketing jar in the client's `mods` directory and, for multiplayer, the
dedicated server's `mods` directory. Stop the game and server before replacing
an installed jar. Do not install two ticketing adapters together, or unpack the
nested common and library jars into `mods` separately.

For [0.1.0-alpha.1](https://github.com/nemoshu/UKTicketingModV2/releases/tag/v0.1.0-alpha.1),
choose the row for your Minecraft version. Download the jar from that release
and compare its SHA-256 with the matching entry in `SHA256SUMS`.

| Minecraft | Game Java | Fabric Loader | Fabric API | Ticketing jar |
|---|---|---|---|---|
| 1.20.1 | 17 | 0.16.14 | 0.92.6+1.20.1 | `uk-ticketing-mod-mc-1.20.1-0.1.0-alpha.1.jar` |
| 1.21.1 | 21 | 0.20.1 | 0.116.17+1.21.1 | `uk-ticketing-mod-mc-1.21.1-0.1.0-alpha.1.jar` |
| 1.21.11 | 21 | 0.20.1 | 0.141.6+1.21.11 | `uk-ticketing-mod-mc-1.21.11-0.1.0-alpha.1.jar` |
| 26.3 | 25 | 0.20.1 | 0.165.2+26.3 | `uk-ticketing-mod-mc-26.3-0.1.0-alpha.1.jar` |

The release notes describe the installed-client checks and their limits.
A development build can have the same filename and different contents. Use
the requirements and checksums for the release you install. Players using a
packaged jar do not need Gradle.

## Open the local web interface

Start the selected world or dedicated server. With no ticketing web
configuration file, the web interface is enabled at
`http://127.0.0.1:8765/`. Open that address in a browser **on the machine running
the world or server**. The bundled manual is at
`http://127.0.0.1:8765/manual/`; administrator sign-in is at
`http://127.0.0.1:8765/admin/login`.

The web listener stays local unless its own configuration is changed. The game
server separately follows `server.properties`; its `server-ip` and `server-port`
do not configure the web listener. Joining a remote game does not make the
server's web interface available on the player's own loopback address. Do not
forward the web port as part of routine game setup.

Keep the default local binding for initial setup. Do not expose administrator
credentials or the plain-HTTP interface to an untrusted network. If the local
page does not open, check that the world/server is running, that startup did
not report a port conflict, and that an existing web configuration has not
changed the address or disabled the listener.

## Create the first web administrator

There are no supplied administrator credentials. At the **trusted dedicated-
server console**, type the following command, replacing both placeholders with
your own values and omitting the angle brackets:

```text
ukticketing web-admin add <username> <password>
```

The password is typed into the console as part of the command. Keep console
access, command history and any recordings private; do not paste credentials
into public chat, issue reports or screenshots. The username accepts 3 to 32
letters, numbers, dots, underscores or hyphens; the password needs at least
eight characters. Use a unique password, not a shared example password.

An authorised level-4 operator can instead run
`/ukticketing web-admin add <username> <password>` in-game. Minecraft operator
authority and web administrator sign-in are separate. After the command reports
success, open **Admin Login**, enter those credentials, and select **Log in**.
Manage later accounts through [Administrator accounts](#surface-admin-accounts).

## Load fare data deliberately

A new setup needs published fare data before meaningful travel can be priced.
For your own network, follow [Fare data](#surface-admin-fare-data) to create,
validate and publish a snapshot whose validity date covers the intended travel
date. Creating a draft alone does not activate it.

For a disposable demonstration, download
`uk-ticketing-mod-example-configuration-0.1.0-alpha.1.json` from the
[alpha.1 release](https://github.com/nemoshu/UKTicketingModV2/releases/tag/v0.1.0-alpha.1).
Check its SHA-256 against `SHA256SUMS` on that page. The example includes
fictional stations and test fares. Its start date is for the demonstration.
Do not use it for current fare quotes. The example takes effect only
after you import it and its snapshot becomes active.

To import a bundle you have chosen and inspected:

1. Sign in and open **Admin Back-office**, then **Fare data** and
   **Configuration bundle**.
2. Select **Import bundle**, paste the complete JSON document, and select
   **Preview import**.
3. On **Confirm Configuration Import**, inspect the validation result, counts
   and sections being replaced. Do not proceed with unexpected replacements.
4. Select **Apply import** only after that review, then check **Published
   snapshots** for the expected active data.

The example supplies only the `fareDataSnapshots` section. Set up administrator
accounts, Travelcard products, concessions, validation devices and bus or tram
catalogues separately.
Other bundles can replace more sections. See [Exporting and importing
configuration](#surface-admin-configuration-bundle) for replacement rules and
sensitive export contents.

## Set up a reader and ticket machine

Use station identifiers from the active published data, not a station's display
name or a coordinate. In a disposable demonstration, place a **Standalone
Validator** and a **POM** ticket machine from the ticketing creative inventory.
These setup operations require Minecraft operator permission level 2.

1. In **Admin Back-office**, open **Validation devices**. Create a record with a
   new **Configuration number**, form **Standalone validator**, mode **Standard
   bidirectional**, the selected **Station id**, and **Accept Nautilus** selected.
   Select **Save configuration**.
2. Sneak-use the placed validator, enter the same **Configuration** number and
   select **Save**. Check the binding confirmation. A nonblank number binds an
   existing record; editing the other fields does not edit that record.
3. Bind the placed ticket machine using its block coordinates and the same
   published station identifier:

```text
/ukticketing pom-station <x> <y> <z> <station-id>
```

Replace every placeholder with the actual block coordinates or identifier.
The command can also be entered without `/` at the dedicated-server console.
It reports success only for a ticket machine at that position and a recognised
station. An unbound ticket machine cannot issue or top up cards.

Use the ticket machine with an empty hand and select **Purchase Nautilus**, then
choose the opening balance. Hold the issued card in the main hand when touching
the validator. Check the displayed result and card effects; a rejection is not
a completed journey. Do not treat demonstration fares as a real fare quote.
For travel, place and configure readers at the required locations and follow
[Card and barriers in-world](#surface-inworld-card-and-barriers).

See [Setting up a device](#surface-inworld-device-config) for other forms and
binding errors, [Devices and gatelines](#surface-admin-devices-gateline) for
managed records, and [The ticket machine](#surface-inworld-pom) for top-up,
history and operator controls. Log out of the web back-office when finished;
save and stop the server normally before copying or restoring world data.
