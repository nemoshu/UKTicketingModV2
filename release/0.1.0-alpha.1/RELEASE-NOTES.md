# UK Ticketing Mod 0.1.0-alpha.1

This alpha simulates a card-based ticketing system with Nautilus Cards,
barriers, validators, ticket machines and a local web back-office. All
payments are simulated. The project is independent of transport operators
and Minecraft's owners.

## Installation and requirements

Install the matching jar and its dependencies on both the client and
multiplayer server. Use one ticketing adapter and keep its nested libraries
inside the jar. Verify the published SHA-256 before use.

| Minecraft | Game Java | Fabric Loader | Fabric API | Mod jar |
|---|---:|---|---|---|
| 1.20.1 | 17 | 0.16.14 | 0.92.6+1.20.1 | `uk-ticketing-mod-mc-1.20.1-0.1.0-alpha.1.jar` |
| 1.21.1 | 21 | 0.20.1 | 0.116.17+1.21.1 | `uk-ticketing-mod-mc-1.21.1-0.1.0-alpha.1.jar` |
| 1.21.11 | 21 | 0.20.1 | 0.141.6+1.21.11 | `uk-ticketing-mod-mc-1.21.11-0.1.0-alpha.1.jar` |
| 26.3 | 25 | 0.20.1 | 0.165.2+26.3 | `uk-ticketing-mod-mc-26.3-0.1.0-alpha.1.jar` |

The getting-started manual covers world setup, station data and device
configuration. Use the repository's Releases page for downloads and the
Issues page for support.
[Manual](https://github.com/nemoshu/UKTicketingModV2/blob/main/user-manual/content/surface-getting-started.md)
[Releases](https://github.com/nemoshu/UKTicketingModV2/releases)
[Issues](https://github.com/nemoshu/UKTicketingModV2/issues)

## First setup

Start in a new disposable world. The web interface defaults to
`http://127.0.0.1:8765/` on the machine running the world or server. It
remains local unless its own configuration is changed. Configure the
game port separately. New worlds have no supplied administrator
credentials. Create the first administrator from a trusted server console
as described in the manual. Keep console access, history and recordings
private, since the command contains the chosen password.

A fresh world starts without fare data. The separate example file,
`uk-ticketing-mod-example-configuration-0.1.0-alpha.1.json`, supplies
demo fares and includes fictional stations. Verify the example's
SHA-256, preview the import and review the proposed replacement before
applying it. Back up your existing data first. Configure user accounts,
devices and products separately.

## Known limits

- The ticket machine can keep showing “Showing recent journey history.”
  after you leave History. This is a display issue.
- Barrier and emergency sounds use interim synthetic audio. Validator
  recordings have separate provenance.
- Back up your world and ticketing data before changing versions or
  importing a bundle. This alpha provides no upgrade guarantee. The storage
  replay corpus covers selected stores.

## Acceptance evidence

Installed-client checks passed on the exact mod candidate for each of
the four targets. Each run covered device configuration, the card tooltip,
physical gate passage with tap and card effects, and ticket-machine history.

- In the 1.20.1 and 1.21.1 runs, the Fabric server launcher downloaded
  the game server jar and eight libraries on first start. The mod jars
  were verified. The downloaded runtime files are unavailable for a
  repeat checksum check.
- The 1.21.11 acceptance record includes recovered screenshots and
  observations from the operator transcript. The original evidence
  manifest was lost when temporary files expired.
- Both 26.3 game processes resolved Gson 2.14.0 from the game runtime.
  The mod jar contains a separate, unused nested Gson 2.10.1 archive.
- The vanilla client's authentication and Realms requests failed in
  the offline test profiles.

## Own-work licence

Nemo Shu's original project software and associated documentation use the
MIT licence within the accompanying `COPYRIGHT-SCOPE.md`. Keep
`LICENSE-UKTM.txt` and `COPYRIGHT-SCOPE.md` with the example download.
Dependencies, recordings and game assets retain their separate terms.
See the packaged third-party notices and source provenance. Trademarks
remain with their respective owners.
