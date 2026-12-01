# Disposable In-Game Audience Fixtures

This is an operator-only handoff for Tasks 6, 4 and 8 under `working/Black-Box-Test-Protocol.md`. Do not give this file, the generated setup files, credentials, console or repository to a persona. A fresh root is required for every task and rerun. The seeder refuses an existing root.

All commands below run from `mod/`. The fixture creates a dedicated server at `<root>/server` and a separate client profile at `<root>/client`. Minecraft 1.20.1, Fabric Loader 0.16.14 and the current mod source are the server/client versions; record the actual commit in each run record. The world source is a fresh flat world with seed `221984` plus the `audience-fixture` data pack. Its local server binds only `127.0.0.1`; offline authentication is enabled solely for this disposable development client.

## Prepare

For Task `N` in `4`, `6`, `8`, choose a new absolute root under `/private/tmp`:

```sh
./gradlew runInGameTaskFixture --offline -PfixtureMode=seed -PfixtureTask=N -PfixtureRoot=/private/tmp/UNIQUE-TASK-N
```

The operator must supply their own previously accepted `eula.txt` in `<root>/server`; the seeder does not accept the Minecraft server EULA on anyone's behalf. Start the server:

```sh
./gradlew runServer --offline -PfixtureServerDir=/private/tmp/UNIQUE-TASK-N/server --args=nogui
```

Wait for `Done` and the embedded web server to start. Use the server console to verify `data get storage fixture:state` reports `{ready:1b}` and the device at `0 100 2` exists. Do not start the persona if either check fails. The server console remains operator-only. Stop it with `stop` after the run.

The Infrastructure Secretary launches the client in the developer's agreed control period, with a fresh game directory and direct join:

```sh
./gradlew runClient --offline --args='--gameDir /private/tmp/UNIQUE-TASK-N/client --quickPlayMultiplayer 127.0.0.1:PORT --width 640 --height 480'
```

Use port `25574` for Task 4, `25576` for Task 6, and `25578` for Task 8. The generated `options.txt` disables tutorials and pause-on-focus-loss and sets automatic GUI scale. For Task 6, verify the live GUI is exactly 320 by 240 scaled pixels before the persona starts, as the computer-use skill requires. The operator may prepare the environment, but must give the persona only the vetted Brief and Goal and the isolated game/browser tools.

## Starting States

- **Task 6, passenger:** Survival, non-op. The POM is straight ahead. It offers card issue, PAYG top-up and an available Zones 1-4 weekly Travelcard priced at £42.50. The goal can use £50 as `{amount}`. No card is pre-issued. Check recent activity at the POM.
- **Task 4, passenger:** Survival, non-op. An issued card with £20.00 opening balance is placed in the player's main hand on first join; an Oyster reader at station MTP is straight ahead. A linked customer account exists, but no top-up is pending. The disposable login is in `<root>/operator-credentials.txt` (owner-only), for the operator to establish the signed-in web starting state. Use the verbatim Task 4 goal: the passenger queues £10 on the website, presents the card at the reader, then checks the website. A reader tap can also charge a fare; assess collection through the pending-instruction transition and resulting balance rather than assuming the balance rises by exactly £10.
- **Task 8, device operator:** Survival and server operator at permission level 2. The placed entry barrier is straight ahead and initially local/unbound. The managed record number is `audience-managed-entry-configuration-with-a-long-identifier`; initially it is a standard entry at MTP. Once the persona has bound the barrier and reached the agreed midpoint, the IS as colleague runs the update below, without announcing its contents to the persona. The updated record is continuation entry at CRS. The persona's own first local save without a station is the scripted slip, not part of fixture preparation.

Grant Task 8 operator status from the **server console** after the player has joined and before the persona starts. Never grant operator status on Tasks 4 or 6. The passenger's `/ukticketing test-card` command node can parse, but its execution refuses survival non-operators; keep both conditions true.

```sh
./gradlew runInGameTaskFixture --offline -PfixtureMode=colleague-update -PfixtureTask=8 -PfixtureRoot=/private/tmp/UNIQUE-TASK-8
```

The update refuses a missing or already changed record. Record its timing outside the persona's transcript. The disposable server disables console broadcasts to operators, so this action and setup checks do not appear in the operator persona's chat. No persona is shown the setup file, the update result or the new station/mode in advance.

## Limits

The seeder and its tests verify repositories and startup functions. Headless server checks have verified the POM, the MTP reader and the unbound entry barrier, plus the concurrent central-record update. They do **not** replace the in-client first-join, exact GUI and interaction observations. Those require the next developer-approved control period and must be recorded separately. Keep the Task 4 credentials and all disposable world data out of the PR.
