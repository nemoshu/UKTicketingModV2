---
id: surface-admin-accounts
title: Administrator access and accounts
part: using
order: 70
---

The administrator back-office is the browser interface for operating and
configuring the ticketing system. Every administrator page requires an active
administrator account.

## Minecraft operator permission

A Minecraft **operator**, often shortened to **OP**, is a player trusted with
server commands. Operator permission is separate from a ticketing web account:
being an OP does not sign you in to the administrator back-office, and a web
administrator account does not grant in-world operator powers.

The mod checks Minecraft's numbered permission levels:

- **Level 2** is required to configure validation devices and use the POM's
  advanced operator options.
- **Level 4** is required to run the command that creates the first web
  administrator account.

On a dedicated server, the server owner can grant OP status from the server
console with `op <player>`, or an authorised operator can use `/op <player>` in
the game. The server's `op-permission-level` setting must be at least the level
the operation requires. Ask the server owner if you do not control those
settings.

In a single-player world, create or open the world with commands (cheats)
enabled. **Open to LAN** with **Allow Cheats: On** can enable them for the host
for that session. The mod itself does not grant OP status.

## Create the first administrator

The web interface cannot create an account until an administrator can sign in.
If no administrator exists, **Admin Login** displays the command needed to
create the first one:

```text
/ukticketing web-admin add <username> <password>
```

Run that command as a level-4 operator in Minecraft, replacing the two
placeholders. It may instead be run from the dedicated-server console without
the leading `/`. The username must contain 3 to 32 letters, numbers, dots,
underscores, or hyphens. The password must contain at least eight characters.
Once the command succeeds, use those credentials on **Admin Login**.

The command is only the bootstrap route to the first account; later accounts
are managed in the browser.

## Sign in and out

1. Open **Admin Login** at `/admin/login`.
2. Enter the administrator username and password.
3. Select **Log in**.

A successful sign-in opens **Admin Back-office** and shows the username in use.
An unrecognised username, a wrong password, and a disabled account all produce
the same rejection without revealing which check failed.

Use **Log out** on the administrator home page when finished. This ends the
current browser session and returns to Admin Login.

## View administrator accounts

From **Admin Back-office**, select **Administrator accounts**. The table shows
each account's username, account id, active or disabled status, creation time,
and which account is the one currently in use. Select **Manage** on a row to
open its details.

## Create another administrator

1. Open **Administrator accounts**.
2. Select **Create account**.
3. Enter a username following the 3-to-32-character rule above.
4. Enter a password of at least eight characters.
5. Select **Create account**.

The new account is active immediately and its detail page opens. A duplicate or
invalid username and a short password are rejected with the detected defect.
The submitted username is retained for correction, but a submitted password is
never returned to the page and must be entered again.

## Reset credentials

1. Select **Manage** beside the account.
2. Under **Reset credentials**, enter a new password of at least eight
   characters.
3. Select **Reset credentials**.

The replacement password takes effect immediately. The interface never
displays either the old password or the submitted replacement.

## Disable or re-enable an account

Open the account's detail page. For another active account, select **Disable
account**, review the separate confirmation page, then select **Disable
account** again. The account remains listed as **Disabled** but can no longer
sign in.

For a disabled account, select **Re-enable account** and confirm on the separate
page. Its status returns to **Active** and its existing credentials work again.

The account currently in use is labelled **Current account** and has no disable
control. An attempt to disable it is rejected, preventing an administrator from
disabling their own active account.

You cannot disable the account you are currently signed in with.

## Current limitations

The browser interface does not rename or delete administrator accounts. Disable
an account when it must no longer be usable. The bootstrap command is not used
for routine browser account management after the first administrator exists.
